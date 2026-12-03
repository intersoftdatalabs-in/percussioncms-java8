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
package com.percussion.rx.config.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.percussion.rx.config.data.PSConfigStatus;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.TypedQuery;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Order;
import javax.persistence.criteria.Path;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import org.hibernate.Session;
import org.junit.Test;

/** Unit tests for JPA {@link CriteriaQuery} usage in {@link PSConfigStatusMgr}. */
public class PSConfigStatusMgrCriteriaTest {

  private static final class RecordingStub {
    int whereCallCount = 0;
    int orderByCallCount = 0;
    int createQueryCallCount = 0;
    int setMaxResultsCallCount = 0;
    int getResultListCallCount = 0;
    Integer maxResultsArg = null;
    boolean andCalled = false;
    final List<String> equalChecks = new ArrayList<>();
    final List<String> orderDirections = new ArrayList<>();
    final List<Order> orderByArgs = new ArrayList<>();
    final List<Predicate> andInputPredicates = new ArrayList<>();
    List<PSConfigStatus> queryResults = Collections.emptyList();

    EntityManager createEntityManager(final boolean expectMaxResults) {
      final ClassLoader cl = getClass().getClassLoader();
      final Predicate andPredicateProxy = proxy(cl, Predicate.class, (p, m, a) -> null);

      final CriteriaQuery<?> criteriaQueryProxy =
          proxy(
              cl,
              CriteriaQuery.class,
              (p, m, a) -> {
                String name = m.getName();
                if ("from".equals(name)) {
                  return proxy(
                      cl,
                      Root.class,
                      (rp, rm, ra) -> {
                        if ("get".equals(rm.getName()) && ra != null && ra.length == 1) {
                          final String attrName = String.valueOf(ra[0]);
                          return proxy(
                              cl,
                              Path.class,
                              (pp, pm, pa) -> "toString".equals(pm.getName()) ? attrName : null);
                        }
                        return null;
                      });
                }
                if ("where".equals(name)) {
                  whereCallCount++;
                  return p;
                }
                if ("orderBy".equals(name)) {
                  orderByCallCount++;
                  if (a != null) {
                    if (a.length == 1 && a[0] instanceof Order[]) {
                      Collections.addAll(orderByArgs, (Order[]) a[0]);
                    } else if (a.length == 1 && a[0] instanceof List) {
                      for (Object o : (List<?>) a[0]) {
                        if (o instanceof Order) {
                          orderByArgs.add((Order) o);
                        }
                      }
                    } else {
                      for (Object o : a) {
                        if (o instanceof Order) {
                          orderByArgs.add((Order) o);
                        }
                      }
                    }
                  }
                  return p;
                }
                return null;
              });

      final CriteriaBuilder criteriaBuilderProxy =
          proxy(
              cl,
              CriteriaBuilder.class,
              (p, m, a) -> {
                String name = m.getName();
                if ("createQuery".equals(name)) {
                  return criteriaQueryProxy;
                }
                if ("lower".equals(name) && a != null && a.length == 1) {
                  return a[0];
                }
                if ("like".equals(name)) {
                  return proxy(cl, Predicate.class, (pp, pm, pa) -> null);
                }
                if ("equal".equals(name) && a != null && a.length == 2) {
                  equalChecks.add(a[0] + "=" + a[1]);
                  return proxy(cl, Predicate.class, (pp, pm, pa) -> null);
                }
                if ("and".equals(name) && a != null) {
                  andCalled = true;
                  if (a.length == 1 && a[0] instanceof Predicate[]) {
                    Collections.addAll(andInputPredicates, (Predicate[]) a[0]);
                  } else {
                    for (Object arg : a) {
                      if (arg instanceof Predicate) {
                        andInputPredicates.add((Predicate) arg);
                      }
                    }
                  }
                  return andPredicateProxy;
                }
                if (("asc".equals(name) || "desc".equals(name)) && a != null && a.length == 1) {
                  final String dir = name + "(" + a[0] + ")";
                  orderDirections.add(dir);
                  return proxy(
                      cl,
                      Order.class,
                      (op, om, oa) -> "toString".equals(om.getName()) ? dir : null);
                }
                return null;
              });

      final Session sessionProxy =
          proxy(
              cl,
              Session.class,
              (p, m, a) -> {
                if ("getCriteriaBuilder".equals(m.getName())) {
                  return criteriaBuilderProxy;
                }
                return null;
              });

      return proxy(
          cl,
          EntityManager.class,
          (p, m, a) -> {
            String name = m.getName();
            if ("unwrap".equals(name)) {
              return sessionProxy;
            }
            if ("createQuery".equals(name)) {
              createQueryCallCount++;
              return createTypedQueryProxy(cl, expectMaxResults);
            }
            return null;
          });
    }

    private TypedQuery<PSConfigStatus> createTypedQueryProxy(
        ClassLoader cl, final boolean expectMaxResults) {
      final TypedQuery<?>[] holder = new TypedQuery<?>[1];
      final boolean[] maxResultsCalledOnThis = new boolean[1];
      holder[0] =
          proxy(
              cl,
              TypedQuery.class,
              (p, m, a) -> {
                String name = m.getName();
                if ("setMaxResults".equals(name) && a != null && a.length == 1) {
                  setMaxResultsCallCount++;
                  maxResultsArg = (Integer) a[0];
                  maxResultsCalledOnThis[0] = true;
                  return holder[0];
                }
                if ("getResultList".equals(name)) {
                  getResultListCallCount++;
                  if (expectMaxResults) {
                    assertTrue(
                        "setMaxResults(1) must be called on the same TypedQuery instance",
                        maxResultsCalledOnThis[0]);
                  }
                  return queryResults;
                }
                return null;
              });
      @SuppressWarnings("unchecked")
      TypedQuery<PSConfigStatus> typedQuery = (TypedQuery<PSConfigStatus>) holder[0];
      return typedQuery;
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(ClassLoader cl, Class<T> iface, InvocationHandler handler) {
      return (T)
          Proxy.newProxyInstance(
              cl,
              new Class<?>[] {iface},
              (Object proxy, Method method, Object[] args) -> {
                if (method.getDeclaringClass() == Object.class) {
                  String mName = method.getName();
                  if ("equals".equals(mName)) {
                    return proxy == args[0];
                  }
                  if ("hashCode".equals(mName)) {
                    return System.identityHashCode(proxy);
                  }
                }
                return handler.invoke(proxy, method, args);
              });
    }
  }

  private static PSConfigStatusMgr createManager(EntityManager em) throws Exception {
    PSConfigStatusMgr mgr = new PSConfigStatusMgr();
    Field emField = PSConfigStatusMgr.class.getDeclaredField("entityManager");
    emField.setAccessible(true);
    emField.set(mgr, em);
    return mgr;
  }

  @Test
  public void testFindLastSuccessfulConfigStatusCombinesPredicatesAndLimitsToOne()
      throws Exception {
    RecordingStub stub = new RecordingStub();
    PSConfigStatus expected = new PSConfigStatus();
    expected.setConfigName("pkgA");
    stub.queryResults = Collections.singletonList(expected);

    PSConfigStatusMgr mgr = createManager(stub.createEntityManager(true));
    PSConfigStatus actual = mgr.findLastSuccessfulConfigStatus("pkgA");

    assertSame(expected, actual);
    assertEquals("criteria.where must be called once", 1, stub.whereCallCount);
    assertTrue("Predicates must be combined via builder.and(...)", stub.andCalled);
    assertEquals(2, stub.andInputPredicates.size());
    assertTrue(stub.equalChecks.contains("configName=pkgA"));
    assertTrue(stub.equalChecks.contains("status=" + PSConfigStatus.ConfigStatus.SUCCESS));
    assertEquals(1, stub.createQueryCallCount);
    assertEquals(1, stub.setMaxResultsCallCount);
    assertEquals(Integer.valueOf(1), stub.maxResultsArg);
    assertEquals(1, stub.getResultListCallCount);

    // Empty result returns null
    RecordingStub emptyStub = new RecordingStub();
    PSConfigStatusMgr emptyMgr = createManager(emptyStub.createEntityManager(true));
    assertNull(emptyMgr.findLastSuccessfulConfigStatus("pkgA"));
  }

  @Test
  public void testFindConfigStatusSetsBothOrderByClausesInSingleCall() throws Exception {
    RecordingStub stub = new RecordingStub();
    PSConfigStatusMgr mgr = createManager(stub.createEntityManager(false));
    mgr.findConfigStatus("pkg%");

    assertEquals("criteria.orderBy must be called once", 1, stub.orderByCallCount);
    assertEquals(2, stub.orderByArgs.size());
    assertEquals("asc(configName)", stub.orderByArgs.get(0).toString());
    assertEquals("desc(dateApplied)", stub.orderByArgs.get(1).toString());
  }

  @Test
  public void testDeleteConfigStatusSetsBothOrderByClausesInSingleCall() throws Exception {
    RecordingStub stub = new RecordingStub();
    PSConfigStatusMgr mgr = createManager(stub.createEntityManager(false));
    mgr.deleteConfigStatus("pkg%");

    assertEquals("criteria.orderBy must be called once", 1, stub.orderByCallCount);
    assertEquals(2, stub.orderByArgs.size());
    assertEquals("asc(configName)", stub.orderByArgs.get(0).toString());
    assertEquals("asc(dateApplied)", stub.orderByArgs.get(1).toString());
  }
}
