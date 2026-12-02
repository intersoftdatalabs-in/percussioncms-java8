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

    StringBuilder message = new StringBuilder();
    message.append(locationSuffix(exception, true));

    // Walk the full causal chain so SMTP (and other) root causes are visible
    // at ERROR level without requiring DEBUG. The first cause keeps the
    // legacy " Cause:" label for backward compatibility with existing logs.
    Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<Throwable, Boolean>());
    seen.add(exception);
    appendNextExceptionChain(message, exception, seen);

    Throwable cause = exception.getCause();
    int depth = 1;
    while (cause != null && depth <= MAX_CAUSE_DEPTH && seen.add(cause)) {
      String label = depth == 1 ? " Cause:" : " Cause[" + depth + "]:";
      String causeMsg = cause.getMessage();
      if (causeMsg == null || causeMsg.equals("")) {
        causeMsg = cause.getLocalizedMessage();
      }
      if (causeMsg == null || causeMsg.equals("")) {
        causeMsg = cause.toString();
      }
      message.append(label).append(causeMsg);
      message.append(locationSuffix(cause, false));
      appendNextExceptionChain(message, cause, seen);
      cause = cause.getCause();
      depth++;
    }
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
   * Formats the top-level message plus class/line location suffix.
   *
   * @param exception the exception to format, never {@code null}.
   * @param preferLocalized {@code true} to prefer the localized message (top level legacy
   *     behavior), {@code false} for causes (legacy behavior used {@code getMessage()}).
   * @return the formatted message with location suffix, never {@code null}.
   */
  private static String locationSuffix(Throwable exception, boolean preferLocalized) {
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
    StackTraceElement[] trace = exception.getStackTrace();
    if (trace != null && trace.length > 0) {
      message = message + " C:" + trace[0].getClassName() + ":L:" + trace[0].getLineNumber();
    } else {
      message = message + " C:" + exception.getClass().getName() + ":L:?";
    }
    return message;
  }

  /**
   * Appends any {@code getNextException()} chain (e.g. {@code javax.mail.MessagingException}) via
   * reflection so no compile-time JavaMail dependency is required.
   *
   * @param message the log line under construction, never {@code null}.
   * @param exception the exception to inspect, never {@code null}.
   * @param seen identity set of already-rendered throwables, never {@code null}.
   */
  private static void appendNextExceptionChain(
      StringBuilder message, Throwable exception, Set<Throwable> seen) {
    try {
      Method nextMethod = exception.getClass().getMethod("getNextException");
      if (!Throwable.class.isAssignableFrom(nextMethod.getReturnType())) {
        return;
      }
      Object next = nextMethod.invoke(exception);
      int depth = 1;
      while (next instanceof Throwable && depth <= MAX_CAUSE_DEPTH && seen.add((Throwable) next)) {
        Throwable nextThrowable = (Throwable) next;
        String nextMsg = nextThrowable.getMessage();
        if (nextMsg == null || nextMsg.equals("")) {
          nextMsg = nextThrowable.toString();
        }
        message.append(" NextException[").append(depth).append("]:").append(nextMsg);
        message.append(locationSuffix(nextThrowable, false));
        next = nextMethod.invoke(nextThrowable);
        depth++;
      }
    } catch (NoSuchMethodException e) {
      // Most exception types have no getNextException; nothing to append.
    } catch (Exception e) {
      log.debug("Unable to extract getNextException chain: {}", e.getMessage());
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
