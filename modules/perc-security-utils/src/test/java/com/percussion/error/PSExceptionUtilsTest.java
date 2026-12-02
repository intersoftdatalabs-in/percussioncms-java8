/*
 * Copyright 1999-2026 Percussion Software, Inc.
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
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.percussion.error;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

/** Unit tests for {@link PSExceptionUtils} causal-chain log rendering (issue #478). */
public class PSExceptionUtilsTest {

  @Test
  public void singleCauseKeepsLegacyFormat() {
    Exception cause = new IllegalStateException("bad host");
    cause.fillInStackTrace();
    Exception outer = new RuntimeException("send failed", cause);
    outer.fillInStackTrace();
    String msg = PSExceptionUtils.getMessageForLog(outer);
    assertTrue(msg.contains("send failed"));
    // Boundary assertion: the cause message must appear exactly once, followed by its location.
    assertTrue(msg.contains(" Cause:bad host C:"));
    assertEquals(1, countOccurrences(msg, "bad host"));
  }

  @Test
  public void deepChainExposesRootCause() {
    Exception root = new IllegalArgumentException("535 auth rejected");
    Exception mid = new RuntimeException("mail dispatch failed", root);
    Exception outer = new RuntimeException("report mail failed", mid);
    String msg = PSExceptionUtils.getMessageForLog(outer);
    assertTrue(msg.contains("report mail failed"));
    assertTrue(msg.contains(" Cause:mail dispatch failed C:"));
    assertTrue(msg.contains(" Cause[2]:535 auth rejected C:"));
    assertEquals(1, countOccurrences(msg, "535 auth rejected"));
  }

  @Test
  public void emptyStackTraceIsSafe() {
    Exception e = new RuntimeException("no trace");
    e.setStackTrace(new StackTraceElement[0]);
    String msg = PSExceptionUtils.getMessageForLog(e);
    assertTrue(msg.contains("no trace"));
    assertTrue(msg.contains("L:?"));
  }

  @Test
  public void nullExceptionIsSafe() {
    assertTrue(PSExceptionUtils.getMessageForLog((Throwable) null).contains("null"));
  }

  /** Mimics a messaging exception exposing a next-exception chain without that dependency. */
  public static class NextChainedException extends Exception {
    private final Throwable next;

    public NextChainedException(String message, Throwable next) {
      super(message);
      this.next = next;
    }

    public Throwable getNextException() {
      return next;
    }
  }

  @Test
  public void nextExceptionChainIsRendered() {
    Exception smtpDetail = new RuntimeException("530 must issue starttls");
    Exception mailEx = new NextChainedException("send to server failed", smtpDetail);
    Exception outer = new RuntimeException("report failed", mailEx);
    String msg = PSExceptionUtils.getMessageForLog(outer);
    assertTrue(msg.contains("NextException[1]:530 must issue starttls C:"));
    assertEquals(1, countOccurrences(msg, "530 must issue starttls"));
  }

  @Test
  public void multiHopNextExceptionChainIsRendered() {
    Exception rootDetail = new RuntimeException("certificate path failure");
    // A next link whose own class exposes no getNextException (e.g. a plain connect failure).
    Exception inner = new PlainNextException("handshake failed", rootDetail);
    Exception outerLink = new NextChainedException("send to server failed", inner);
    Exception outer = new RuntimeException("report failed", outerLink);
    String msg = PSExceptionUtils.getMessageForLog(outer);
    assertTrue(msg.contains(" Cause:send to server failed C:"));
    assertTrue(msg.contains("NextException[1]:handshake failed C:"));
    // Nested causes under a next link continue the shared depth counter.
    assertTrue(msg.contains(" Cause[2]:certificate path failure C:"));
  }

  /** Next link without its own getNextException method (e.g. a plain connect failure). */
  public static class PlainNextException extends Exception {
    public PlainNextException(String message, Throwable cause) {
      super(message, cause);
    }
  }

  @Test
  public void causeCycleTerminates() {
    Exception first = new RuntimeException("first problem");
    Exception second = new RuntimeException("second problem", first);
    first.initCause(second);
    String msg = PSExceptionUtils.getMessageForLog(first);
    assertTrue(msg.contains("first problem"));
    assertTrue(msg.contains("second problem"));
  }

  @Test
  public void causeDepthIsCapped() {
    List<Exception> chain = new ArrayList<>();
    Exception current = new RuntimeException("root cause");
    chain.add(current);
    for (int i = 0; i < 15; i++) {
      current = new RuntimeException("wrapper " + i, current);
      chain.add(current);
    }
    String msg = PSExceptionUtils.getMessageForLog(current);
    assertTrue(msg.contains("wrapper 14"));
    assertTrue(msg.contains(" Cause[10]:wrapper 4 C:"));
    assertTrue(!msg.contains(" Cause[11]:"));
    assertTrue(!msg.contains("wrapper 3"));
    assertTrue(!msg.contains("root cause"));
  }

  private static int countOccurrences(String text, String sub) {
    int count = 0;
    int from = 0;
    while (true) {
      int at = text.indexOf(sub, from);
      if (at < 0) {
        return count;
      }
      count++;
      from = at + sub.length();
    }
  }
}
