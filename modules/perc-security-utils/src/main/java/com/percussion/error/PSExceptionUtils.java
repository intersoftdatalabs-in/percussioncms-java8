/*
 * Copyright 1999-2023 Percussion Software, Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.percussion.error;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** * A class for common exception utilities. */
public class PSExceptionUtils {

  private static final Logger log = LogManager.getLogger(PSExceptionUtils.class);

  /** Maximum causal-chain depth rendered into the single-line log message. */
  private static final int MAX_CAUSE_DEPTH = 10;

  public static String getMessageForLog(Throwable exception) {
    if (exception == null) {
      return "null exception";
    }

    StringBuilder message = new StringBuilder(messageText(exception, true));
    message.append(locationSuffix(exception));

    // Walk the full causal chain so SMTP (and other) root causes are visible
    // at ERROR level without requiring DEBUG. The first cause keeps the
    // legacy " Cause:" label for backward compatibility with existing logs.
    // The shared depth counter keeps labels unique across nested next-exception chains.
    Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
    seen.add(exception);
    int[] causeDepth = new int[] {1};
    appendNextExceptionChain(message, exception, seen, causeDepth);
    appendCauseChain(message, exception.getCause(), seen, causeDepth);
    return message.toString();
  }

  /**
   * Use when outputting error messages or warnings to the log based on exceptions.
   *
   * <p>The message will be written out localized if the localized message is available and the
   * error message will include C:[ClassName] L:[Line Number] to aid in problem diagnosis without
   * flooding the log with stack traces, Stack traces should only ever be written to the debug log.
   *
   * @param exception A valid exception, never null;
   * @return A string with the message, never null;
   */
  public static String getMessageForLog(Exception exception) {
    return getMessageForLog((Throwable) exception);
  }

  /**
   * Extracts the message text of an exception.
   *
   * @param exception the exception to format, never {@code null}.
   * @param preferLocalized {@code true} to prefer the localized message (top level legacy
   *     behavior), {@code false} for causes (legacy behavior used {@code getMessage()}).
   * @return the message text, never {@code null}.
   */
  private static String messageText(Throwable exception, boolean preferLocalized) {
    String message;
    if (preferLocalized) {
      message = exception.getLocalizedMessage();
      if (message == null || message.equals("")) {
        message = exception.getMessage();
      }
    } else {
      message = exception.getMessage();
    }
    if (message == null || message.equals("")) {
      message = exception.toString();
    }
    return message;
  }

  /**
   * Formats the class/line location suffix.
   *
   * @param exception the exception to format, never {@code null}.
   * @return the location suffix (e.g. {@code " C:com.foo.Bar:L:42"}), never {@code null}.
   */
  private static String locationSuffix(Throwable exception) {
    StackTraceElement[] trace = exception.getStackTrace();
    if (trace != null && trace.length > 0) {
      return " C:" + trace[0].getClassName() + ":L:" + trace[0].getLineNumber();
    }
    return " C:" + exception.getClass().getName() + ":L:?";
  }

  /**
   * Appends the causal chain of an exception, sharing the depth counter so labels stay unique
   * across nested next-exception chains.
   *
   * @param message the log line under construction, never {@code null}.
   * @param cause the first cause to render, may be {@code null}.
   * @param seen identity set of already-rendered throwables, never {@code null}.
   * @param causeDepth single-element array holding the next cause depth to render, never {@code
   *     null}.
   */
  private static void appendCauseChain(
      StringBuilder message, Throwable cause, Set<Throwable> seen, int[] causeDepth) {
    while (cause != null && causeDepth[0] <= MAX_CAUSE_DEPTH && seen.add(cause)) {
      String label = causeDepth[0] == 1 ? " Cause:" : " Cause[" + causeDepth[0] + "]:";
      message.append(label).append(messageText(cause, false));
      message.append(locationSuffix(cause));
      appendNextExceptionChain(message, cause, seen, causeDepth);
      cause = cause.getCause();
      causeDepth[0]++;
    }
  }

  /**
   * Appends any {@code getNextException()} chain (e.g. {@code javax.mail.MessagingException}) via
   * reflection so no compile-time JavaMail dependency is required. The method is re-resolved on
   * each link so chains mixing exception types are handled, and nested causes of each link are
   * walked.
   *
   * @param message the log line under construction, never {@code null}.
   * @param exception the exception to inspect, never {@code null}.
   * @param seen identity set of already-rendered throwables, never {@code null}.
   * @param causeDepth shared cause-depth counter, never {@code null}.
   */
  private static void appendNextExceptionChain(
      StringBuilder message, Throwable exception, Set<Throwable> seen, int[] causeDepth) {
    Throwable current = exception;
    int nextDepth = 1;
    while (nextDepth <= MAX_CAUSE_DEPTH) {
      Method nextMethod;
      try {
        nextMethod = current.getClass().getMethod("getNextException");
      } catch (NoSuchMethodException e) {
        // Most exception types have no getNextException; nothing to append.
        return;
      }
      if (!Throwable.class.isAssignableFrom(nextMethod.getReturnType())
          || !nextMethod.getDeclaringClass().isInstance(current)) {
        return;
      }
      Object nextObj;
      try {
        nextObj = nextMethod.invoke(current);
      } catch (Exception e) {
        log.debug("Unable to extract getNextException chain: {}", e.getMessage());
        return;
      }
      if (!(nextObj instanceof Throwable)) {
        return;
      }
      Throwable next = (Throwable) nextObj;
      if (!seen.add(next)) {
        return;
      }
      message
          .append(" NextException[")
          .append(nextDepth)
          .append("]:")
          .append(messageText(next, false));
      message.append(locationSuffix(next));
      appendCauseChain(message, next.getCause(), seen, causeDepth);
      current = next;
      nextDepth++;
    }
  }

  /**
   * Use when outputting stack trace etc to debug log.
   *
   * @param e A valid exception
   * @return A safe debug string to wrote to the log.
   */
  public static String getDebugMessageForLog(Exception e) {
    try (StringWriter sw = new StringWriter()) {
      try (PrintWriter pw = new PrintWriter(sw)) {
        e.printStackTrace(new PrintWriter(sw));
        return sw.toString().trim();
      }
    } catch (IOException ioException) {
      return "Unable to extract stack trace for exception. Error: "
          + PSExceptionUtils.getMessageForLog(ioException);
    }
  }
}
