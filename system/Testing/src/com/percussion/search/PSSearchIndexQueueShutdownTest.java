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
 *
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.percussion.search;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.percussion.search.data.PSSearchIndexQueueItem;
import com.percussion.search.impl.PSSearchIndexQueue;
import com.percussion.services.notification.IPSNotificationListener;
import com.percussion.services.notification.IPSNotificationService;
import com.percussion.services.notification.PSNotificationEvent;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifies that {@link PSSearchIndexQueue} does not hold DB transactions open during non-DB wait
 * methods, and that {@link PSSearchIndexEventQueue} survives transient {@link RuntimeException}s
 * and shuts down cleanly without hanging.
 */
public class PSSearchIndexQueueShutdownTest {

  @Test
  public void nonDbMethodsAreNotTransactional() throws Exception {
    assertFalse(
        "PSSearchIndexQueue must not have class-level @Transactional",
        PSSearchIndexQueue.class.isAnnotationPresent(Transactional.class));

    String[] nonTransactionalMethods = {
      "waitForPoll", "pollNow", "isShutdown", "shutdown", "resetShutdown"
    };
    for (String name : nonTransactionalMethods) {
      Method m = findMethodByName(PSSearchIndexQueue.class, name);
      assertNotNull("Expected method " + name, m);
      assertFalse(
          name + " must not be @Transactional", m.isAnnotationPresent(Transactional.class));
    }

    String[] transactionalMethods = {
      "loadItems",
      "saveItem",
      "deleteItems",
      "deleteItemsChunk",
      "deleteIdItems",
      "deleteTypeIdItems",
      "deleteAllItems",
      "getEventCount"
    };
    for (String name : transactionalMethods) {
      Method m = findMethodByName(PSSearchIndexQueue.class, name);
      assertNotNull("Expected method " + name, m);
      assertTrue(name + " must be @Transactional", m.isAnnotationPresent(Transactional.class));
    }
  }

  @Test(timeout = 10000L)
  public void queueRecoversFromRuntimeExceptionAndShutsDownCleanly() throws Exception {
    final CountDownLatch loadCalled = new CountDownLatch(1);
    final CountDownLatch shutdownCalled = new CountDownLatch(1);

    IPSSearchIndexQueue stubQueue =
        new IPSSearchIndexQueue() {
          private volatile boolean stopped = false;

          @Override
          public List<PSSearchIndexQueueItem> loadItems(int count) {
            loadCalled.countDown();
            if (!stopped) {
              throw new RuntimeException("Simulated MySQL CommunicationsException");
            }
            return Collections.emptyList();
          }

          @Override
          public int saveItem(PSSearchIndexQueueItem item) {
            return 0;
          }

          @Override
          public void deleteItems(Collection<Integer> queueIds) {}

          @Override
          public void deleteIdItems(int id) {}

          @Override
          public void deleteTypeIdItems(long id) {}

          @Override
          public void deleteAllItems() {}

          @Override
          public int getEventCount() {
            return 0;
          }

          @Override
          public void pollNow() {}

          @Override
          public void waitForPoll(long timeout) throws InterruptedException {
            Thread.sleep(50L);
          }

          @Override
          public void shutdown() {
            stopped = true;
            shutdownCalled.countDown();
          }

          @Override
          public boolean isShutdown() {
            return stopped;
          }
        };

    IPSNotificationService noopNotifications =
        new IPSNotificationService() {
          @Override
          public void addListener(
              PSNotificationEvent.EventType type, IPSNotificationListener listener) {}

          @Override
          public void removeListener(
              PSNotificationEvent.EventType type, IPSNotificationListener listener) {}

          @Override
          public void notifyEvent(PSNotificationEvent event) {}
        };

    PSSearchIndexEventQueue queue = new PSSearchIndexEventQueue(stubQueue, noopNotifications);
    queue.start();
    assertTrue(
        "Expected queue loop to invoke loadItems", loadCalled.await(5L, TimeUnit.SECONDS));

    // Give the loop a moment to enter the RuntimeException backoff sleep, then shut down.
    Thread.sleep(100L);
    queue.shutdown();

    assertTrue(
        "Expected queueService.shutdown() to be called",
        shutdownCalled.await(2L, TimeUnit.SECONDS));
    assertTrue("Expected queue status to be Stopped", "Stopped".equals(queue.getStatus()));
  }

  @Test(timeout = 10000L)
  public void shutdownKeepsShutdownAssertedIfInterruptedWhileWorkerAlive() throws Exception {
    final CountDownLatch workerEnteredWait = new CountDownLatch(1);
    final CountDownLatch allowWorkerExit = new CountDownLatch(1);
    final AtomicBoolean deleteAllCalled = new AtomicBoolean(false);
    final AtomicInteger statusChanges = new AtomicInteger(0);

    IPSSearchIndexQueue blockingQueue =
        new IPSSearchIndexQueue() {
          @Override
          public List<PSSearchIndexQueueItem> loadItems(int count) {
            return Collections.emptyList();
          }

          @Override
          public int saveItem(PSSearchIndexQueueItem item) {
            return 0;
          }

          @Override
          public void deleteItems(Collection<Integer> queueIds) {}

          @Override
          public void deleteIdItems(int id) {}

          @Override
          public void deleteTypeIdItems(long id) {}

          @Override
          public void deleteAllItems() {
            deleteAllCalled.set(true);
          }

          @Override
          public int getEventCount() {
            return 0;
          }

          @Override
          public void pollNow() {}

          @Override
          public void waitForPoll(long timeout) {
            workerEnteredWait.countDown();
            // Simulate a worker stuck in non-interruptible work until released
            while (allowWorkerExit.getCount() > 0) {
              try {
                allowWorkerExit.await();
              } catch (InterruptedException ignored) {
                // Keep blocking until test releases latch
              }
            }
          }

          @Override
          public void shutdown() {}

          @Override
          public boolean isShutdown() {
            return false;
          }
        };

    IPSNotificationService noopNotifications =
        new IPSNotificationService() {
          @Override
          public void addListener(
              PSNotificationEvent.EventType type, IPSNotificationListener listener) {}

          @Override
          public void removeListener(
              PSNotificationEvent.EventType type, IPSNotificationListener listener) {}

          @Override
          public void notifyEvent(PSNotificationEvent event) {
            if (event != null && event.getType() == PSNotificationEvent.EventType.SEARCH_INDEX_STATUS_CHANGE) {
              statusChanges.incrementAndGet();
            }
          }
        };

    PSSearchIndexEventQueue queue = new PSSearchIndexEventQueue(blockingQueue, noopNotifications);
    queue.start();
    assertTrue(
        "Expected worker to enter waitForPoll", workerEnteredWait.await(5L, TimeUnit.SECONDS));

    // Interrupt the caller of shutdown() while the worker thread is still alive
    Thread.currentThread().interrupt();
    try {
      queue.shutdown();
    } finally {
      Thread.interrupted(); // clear interrupt flag for subsequent assertions
    }

    assertTrue(
        "Expected status to remain Shutting down while worker is still alive",
        "Shutting down".equals(queue.getStatus()));

    boolean restartRejected = false;
    try {
      queue.start();
    } catch (IllegalStateException expected) {
      restartRejected = true;
    }
    assertTrue("Expected start() to fail while worker is still alive", restartRejected);

    boolean clearRejected = false;
    try {
      queue.clearQueues();
    } catch (IllegalStateException expected) {
      clearRejected = true;
    }
    assertTrue("Expected clearQueues() to fail while worker is still alive", clearRejected);
    assertFalse(
        "Expected deleteAllItems() not to be called when shutdown is incomplete",
        deleteAllCalled.get());

    int statusChangesBeforeExit = statusChanges.get();

    // Release the worker and verify it clears status to Stopped and publishes final status
    allowWorkerExit.countDown();
    long deadline = System.currentTimeMillis() + 5000L;
    while ((!"Stopped".equals(queue.getStatus()) || statusChanges.get() <= statusChangesBeforeExit)
        && System.currentTimeMillis() < deadline) {
      Thread.sleep(20L);
    }
    assertTrue(
        "Expected status to become Stopped after worker exits, but was: "
            + queue.getStatus()
            + ", threads="
            + dumpFtsThreads(),
        "Stopped".equals(queue.getStatus()));
    assertTrue(
        "Expected SEARCH_INDEX_STATUS_CHANGE to be published on worker exit",
        statusChanges.get() > statusChangesBeforeExit);
  }

  @Test(timeout = 5000L)
  public void waitForPollReturnsImmediatelyWhenShutdownAlreadyAsserted() throws Exception {
    PSSearchIndexQueue queue = new PSSearchIndexQueue();
    queue.shutdown();
    assertTrue("Expected shutdown to be asserted", queue.isShutdown());

    long startMs = System.currentTimeMillis();
    queue.waitForPoll(60_000L);
    long elapsedMs = System.currentTimeMillis() - startMs;

    assertTrue(
        "Expected waitForPoll to return immediately when shutdown is asserted, took "
            + elapsedMs
            + "ms",
        elapsedMs < 1000L);

    queue.resetShutdown();
    assertFalse("Expected resetShutdown to clear shutdown flag", queue.isShutdown());
  }

  private static String dumpFtsThreads() {
    StringBuilder sb = new StringBuilder();
    for (java.util.Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
      if (e.getKey().getName().contains("FTSIndexQueue")) {
        sb.append(e.getKey().getState()).append(":");
        for (StackTraceElement ste : e.getValue()) {
          sb.append(ste).append(";");
        }
      }
    }
    return sb.toString();
  }

  private static Method findMethodByName(Class<?> clazz, String name) {
    for (Method m : clazz.getDeclaredMethods()) {
      if (m.getName().equals(name)) {
        return m;
      }
    }
    return null;
  }
}
