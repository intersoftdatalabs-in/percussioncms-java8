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

package com.percussion.sitemanage.task.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.percussion.services.sitemgr.IPSSite;
import com.percussion.services.sitemgr.data.PSSite;
import java.lang.reflect.Proxy;
import javax.jcr.Node;
import javax.jcr.PathNotFoundException;
import javax.jcr.Property;
import javax.jcr.Value;
import org.junit.Test;

public class PSSiteMapGeneratorTaskTests {

  @Test
  public void testCanonicalUrl() {
    IPSSite testSite = (IPSSite) new PSSite();
    testSite.setDefaultDocument("index.html");
    testSite.setCanonical(true);
    testSite.setCanonicalDist("sections");

    String result = PSSiteMapGeneratorTask.getCanonicalLocation(testSite, "/section1/index.html");

    assertEquals("/section1/", result);

    testSite.setCanonical(false);
    result = PSSiteMapGeneratorTask.getCanonicalLocation(testSite, "/section1/index.html");
    assertEquals("/section1/index.html", result);

    testSite.setCanonical(true);
    testSite.setCanonicalDist("pages");
    result = PSSiteMapGeneratorTask.getCanonicalLocation(testSite, "/section1/index.html");
    assertEquals("/section1/index.html", result);

    testSite.setCanonical(true);
    testSite.setCanonicalDist("sections");
    testSite.setDefaultDocument("index");
    result = PSSiteMapGeneratorTask.getCanonicalLocation(testSite, "/section1/index.html");
    assertEquals("/section1/index.html", result);

    result = PSSiteMapGeneratorTask.getCanonicalLocation(testSite, "/section1/index");
    assertEquals("/section1/", result);
  }

  @Test
  public void testIsHiddenFromSearchHandlesMissingPropertyAndValues() throws Exception {
    assertFalse(PSSiteMapGeneratorTask.isHiddenFromSearch(null));

    Node withoutProp = mockNode(false, null);
    assertFalse(PSSiteMapGeneratorTask.isHiddenFromSearch(withoutProp));

    Node hiddenNode = mockNode(true, "true");
    assertTrue(PSSiteMapGeneratorTask.isHiddenFromSearch(hiddenNode));

    Node visibleNode = mockNode(true, "false");
    assertFalse(PSSiteMapGeneratorTask.isHiddenFromSearch(visibleNode));

    Node nullValueNode = mockNode(true, null);
    assertFalse(PSSiteMapGeneratorTask.isHiddenFromSearch(nullValueNode));

    Node nullStringNode = mockNode(true, false, mockValue(null));
    assertFalse(PSSiteMapGeneratorTask.isHiddenFromSearch(nullStringNode));

    Node multiHiddenNode = mockNode(true, true, mockValue("false"), mockValue("true"));
    assertTrue(PSSiteMapGeneratorTask.isHiddenFromSearch(multiHiddenNode));

    Node multiVisibleNode = mockNode(true, true, mockValue("false"));
    assertFalse(PSSiteMapGeneratorTask.isHiddenFromSearch(multiVisibleNode));
  }

  private static Value mockValue(String propValue) {
    return (Value)
        Proxy.newProxyInstance(
            Value.class.getClassLoader(),
            new Class<?>[] {Value.class},
            (p, m, a) -> "getString".equals(m.getName()) ? propValue : null);
  }

  private static Node mockNode(boolean hasProperty, String propValue) {
    return mockNode(hasProperty, false, propValue == null ? null : mockValue(propValue));
  }

  private static Node mockNode(boolean hasProperty, boolean isMultiple, Value... values) {
    Property property =
        (Property)
            Proxy.newProxyInstance(
                Property.class.getClassLoader(),
                new Class<?>[] {Property.class},
                (p, m, a) -> {
                  if ("isMultiple".equals(m.getName())) {
                    return isMultiple;
                  }
                  if ("getValues".equals(m.getName())) {
                    return values;
                  }
                  if ("getValue".equals(m.getName())) {
                    return values != null && values.length > 0 ? values[0] : null;
                  }
                  return null;
                });
    return (Node)
        Proxy.newProxyInstance(
            Node.class.getClassLoader(),
            new Class<?>[] {Node.class},
            (p, m, a) -> {
              if ("hasProperty".equals(m.getName())) {
                return hasProperty && a != null && "rx:page_noindex".equals(a[0]);
              }
              if ("getProperty".equals(m.getName())) {
                if (!hasProperty) {
                  throw new PathNotFoundException("Property rx:page_noindex not found");
                }
                return property;
              }
              return null;
            });
  }
}
