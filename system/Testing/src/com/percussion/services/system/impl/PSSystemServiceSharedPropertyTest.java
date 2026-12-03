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
import static org.junit.Assert.assertTrue;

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
 * Unit tests for {@link PSSystemService#findSharedPropertiesByName(String)} JPA {@link
 * CriteriaQuery} usage.
 */
public class PSSystemServiceSharedPropertyTest {

  private static final class RecordingStub {
    final List<String> likeChecks = new ArrayList<>();
    final List<String> equalChecks = new ArrayList<>();

    EntityManager createEntityManager() {
      final ClassLoader cl = getClass().getClassLoader();
      final Order orderProxy = proxy(cl, Order.class, (p, m, a) -> null);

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
                if ("where".equals(name) || "orderBy".equals(name)) {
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
                if ("like".equals(name) && a != null && a.length == 2) {
                  likeChecks.add(a[0] + " LIKE " + a[1]);
                  return proxy(cl, Predicate.class, (pp, pm, pa) -> null);
                }
                if ("equal".equals(name) && a != null && a.length == 2) {
                  equalChecks.add(a[0] + " = " + a[1]);
                  return proxy(cl, Predicate.class, (pp, pm, pa) -> null);
                }
                if ("asc".equals(name)) {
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

      final TypedQuery<?> typedQueryProxy =
          proxy(
              cl,
              TypedQuery.class,
              (p, m, a) -> {
                if ("getResultList".equals(m.getName())) {
                  return Collections.emptyList();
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
              return typedQueryProxy;
            }
            return null;
          });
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

  private static PSSystemService createService(EntityManager em) throws Exception {
    PSSystemService service = new PSSystemService(null, null, null, null);
    Field emField = PSSystemService.class.getDeclaredField("entityManager");
    emField.setAccessible(true);
    emField.set(service, em);
    return service;
  }

  @Test
  public void testFindSharedPropertiesByNameBlankUsesLikePercent() throws Exception {
    RecordingStub nullStub = new RecordingStub();
    createService(nullStub.createEntityManager()).findSharedPropertiesByName(null);
    assertEquals(Collections.singletonList("name LIKE %"), nullStub.likeChecks);
    assertTrue("builder.equal must not be used", nullStub.equalChecks.isEmpty());

    RecordingStub emptyStub = new RecordingStub();
    createService(emptyStub.createEntityManager()).findSharedPropertiesByName("");
    assertEquals(Collections.singletonList("name LIKE %"), emptyStub.likeChecks);
    assertTrue("builder.equal must not be used", emptyStub.equalChecks.isEmpty());
  }

  @Test
  public void testFindSharedPropertiesByNamePatternUsesLike() throws Exception {
    RecordingStub stub = new RecordingStub();
    createService(stub.createEntityManager()).findSharedPropertiesByName("foo%");
    assertEquals(Collections.singletonList("name LIKE foo%"), stub.likeChecks);
    assertTrue("builder.equal must not be used", stub.equalChecks.isEmpty());
  }
}
