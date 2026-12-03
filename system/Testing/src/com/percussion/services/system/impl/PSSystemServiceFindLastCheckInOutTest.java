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
package com.percussion.services.system.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import com.percussion.services.catalog.PSTypeEnum;
import com.percussion.services.guidmgr.data.PSGuid;
import com.percussion.services.guidmgr.data.PSLegacyGuid;
import com.percussion.services.system.data.PSContentStatusHistory;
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

/**
 * Unit tests for {@link PSSystemService#findLastCheckInOut(com.percussion.utils.guid.IPSGuid)}.
 */
public class PSSystemServiceFindLastCheckInOutTest {

  private static final class RecordingStub {
    int whereCallCount = 0;
    int createQueryCallCount = 0;
    int setMaxResultsCallCount = 0;
    int getResultListCallCount = 0;
    Integer maxResultsArg = null;
    boolean andCalled = false;
    final List<String> equalChecks = new ArrayList<>();
    final List<Predicate> andInputPredicates = new ArrayList<>();
    Predicate wherePredicateArg = null;
    List<PSContentStatusHistory> queryResults = Collections.emptyList();

    EntityManager createEntityManager() {
      final ClassLoader cl = getClass().getClassLoader();
      final Order orderProxy = proxy(cl, Order.class, (p, m, a) -> null);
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
                  if (a != null && a.length == 1 && a[0] instanceof Predicate) {
                    wherePredicateArg = (Predicate) a[0];
                  }
                  return p;
                }
                if ("orderBy".equals(name)) {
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
                if ("equal".equals(name) && a != null && a.length == 2) {
                  final String field = String.valueOf(a[0]);
                  final String value = String.valueOf(a[1]);
                  equalChecks.add(field + "=" + value);
                  return proxy(
                      cl,
                      Predicate.class,
                      (pp, pm, pa) ->
                          "toString".equals(pm.getName()) ? field + "=" + value : null);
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
                if ("desc".equals(name) && a != null && a.length == 1) {
                  return orderProxy;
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
              return createTypedQueryProxy(cl);
            }
            return null;
          });
    }

    private TypedQuery<PSContentStatusHistory> createTypedQueryProxy(ClassLoader cl) {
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
                  assertTrue(
                      "setMaxResults(1) must be called on the same TypedQuery instance",
                      maxResultsCalledOnThis[0]);
                  return queryResults;
                }
                return null;
              });
      @SuppressWarnings("unchecked")
      TypedQuery<PSContentStatusHistory> typedQuery = (TypedQuery<PSContentStatusHistory>) holder[0];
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

  private static PSSystemService createServiceWithEntityManager(EntityManager em) throws Exception {
    PSSystemService service = new PSSystemService(null, null, null, null);
    Field emField = PSSystemService.class.getDeclaredField("entityManager");
    emField.setAccessible(true);
    emField.set(service, em);
    return service;
  }

  @Test
  public void testFindLastCheckInOutFiltersByContentIdAndTransitionLabelAndLimitsToOne()
      throws Exception {
    RecordingStub stub = new RecordingStub();
    PSContentStatusHistory expected = new PSContentStatusHistory();
    expected.setContentId(1234);
    expected.setTransitionLabel("CheckOut");
    stub.queryResults = Collections.singletonList(expected);

    PSSystemService service = createServiceWithEntityManager(stub.createEntityManager());
    PSContentStatusHistory actual = service.findLastCheckInOut(new PSLegacyGuid(1234, 1));

    assertSame(expected, actual);
    assertEquals("criteria.where must be called exactly once", 1, stub.whereCallCount);
    assertTrue("Predicates must be combined with builder.and(...)", stub.andCalled);
    assertEquals(2, stub.andInputPredicates.size());
    assertTrue(stub.equalChecks.contains("contentId=1234"));
    assertTrue(stub.equalChecks.contains("transitionLabel=CheckOut"));
    assertNotNull(stub.wherePredicateArg);

    assertEquals("createQuery must be called once", 1, stub.createQueryCallCount);
    assertEquals("setMaxResults must be called once", 1, stub.setMaxResultsCallCount);
    assertEquals(Integer.valueOf(1), stub.maxResultsArg);
    assertEquals("getResultList must be called once", 1, stub.getResultListCallCount);
  }

  @Test
  public void testFindLastCheckInOutReturnsNullWhenNoResults() throws Exception {
    RecordingStub stub = new RecordingStub();
    stub.queryResults = Collections.emptyList();

    PSSystemService service = createServiceWithEntityManager(stub.createEntityManager());
    PSContentStatusHistory actual = service.findLastCheckInOut(new PSLegacyGuid(5678, 1));

    assertNull(actual);
    assertEquals(1, stub.createQueryCallCount);
    assertEquals(1, stub.setMaxResultsCallCount);
    assertEquals(1, stub.getResultListCallCount);
  }

  @Test(expected = IllegalArgumentException.class)
  public void testFindLastCheckInOutRejectsNonLegacyGuid() throws Exception {
    RecordingStub stub = new RecordingStub();
    PSSystemService service = createServiceWithEntityManager(stub.createEntityManager());
    service.findLastCheckInOut(new PSGuid(PSTypeEnum.LEGACY_CONTENT, 1234));
  }
}
