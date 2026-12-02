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

import static org.junit.Assert.assertTrue;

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
    assertTrue(msg.contains(" Cause:bad host"));
  }

  @Test
  public void deepChainExposesRootCause() {
    Exception root = new IllegalArgumentException("535 auth rejected");
    Exception mid = new RuntimeException("mail dispatch failed", root);
    Exception outer = new RuntimeException("report mail failed", mid);
    String msg = PSExceptionUtils.getMessageForLog(outer);
    assertTrue(msg.contains("report mail failed"));
    assertTrue(msg.contains(" Cause:mail dispatch failed"));
    assertTrue(msg.contains(" Cause[2]:535 auth rejected"));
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
    assertTrue(msg.contains("NextException[1]:530 must issue starttls"));
  }
}
