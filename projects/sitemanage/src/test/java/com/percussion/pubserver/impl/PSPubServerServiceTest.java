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
package com.percussion.pubserver.impl;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import com.percussion.services.catalog.PSTypeEnum;
import com.percussion.services.guidmgr.IPSGuidManager;
import com.percussion.services.guidmgr.data.PSGuid;
import com.percussion.services.sitemgr.IPSSite;
import com.percussion.services.sitemgr.IPSSiteManager;
import com.percussion.utils.guid.IPSGuid;
import java.lang.reflect.Proxy;
import org.junit.Test;

public class PSPubServerServiceTest {

  @Test
  public void testFindSiteByIdOrNameResolvesNumericIdViaGuid() {
    IPSSite expectedSite = mockSite("percussioncmshelp.intsof.com");
    IPSGuid expectedGuid = new PSGuid(PSTypeEnum.SITE, 301L);
    IPSSiteManager siteMgr = mockSiteManager(expectedGuid, expectedSite, null, null);
    IPSGuidManager guidMgr = mockGuidManager();

    IPSSite result = PSPubServerService.findSiteByIdOrName(siteMgr, guidMgr, "301");
    assertSame(expectedSite, result);
  }

  @Test
  public void testFindSiteByIdOrNameFallsBackToSiteNameOnNonNumericId() {
    String siteName = "percussioncmshelp.intsof.com";
    IPSSite expectedSite = mockSite(siteName);
    IPSSiteManager siteMgr = mockSiteManager(null, null, siteName, expectedSite);
    IPSGuidManager guidMgr = mockGuidManager();

    IPSSite result = PSPubServerService.findSiteByIdOrName(siteMgr, guidMgr, siteName);
    assertSame(expectedSite, result);
  }

  @Test
  public void testFindSiteByIdOrNameReturnsNullForUnknownOrBlankSite() {
    IPSSiteManager siteMgr = mockSiteManager(null, null, null, null);
    IPSGuidManager guidMgr = mockGuidManager();

    assertNull(PSPubServerService.findSiteByIdOrName(siteMgr, guidMgr, "unknown.example.com"));
    assertNull(PSPubServerService.findSiteByIdOrName(siteMgr, guidMgr, "  "));
    assertNull(PSPubServerService.findSiteByIdOrName(siteMgr, guidMgr, null));
  }

  @Test
  public void testFindSiteByIdOrNameFallsBackToNameWhenNumericGuidNotFound() {
    IPSSite namedSite = mockSite("999");
    IPSSiteManager matchingSiteMgr = mockSiteManager(null, null, "999", namedSite);
    IPSSiteManager missingSiteMgr = mockSiteManager(null, null, null, null);
    IPSGuidManager guidMgr = mockGuidManager();

    assertSame(namedSite, PSPubServerService.findSiteByIdOrName(matchingSiteMgr, guidMgr, "999"));
    assertNull(PSPubServerService.findSiteByIdOrName(missingSiteMgr, guidMgr, "999"));
  }

  private static IPSSite mockSite(String name) {
    return (IPSSite)
        Proxy.newProxyInstance(
            IPSSite.class.getClassLoader(),
            new Class<?>[] {IPSSite.class},
            (p, m, a) -> "getName".equals(m.getName()) ? name : null);
  }

  private static IPSGuidManager mockGuidManager() {
    return (IPSGuidManager)
        Proxy.newProxyInstance(
            IPSGuidManager.class.getClassLoader(),
            new Class<?>[] {IPSGuidManager.class},
            (p, m, a) -> {
              if ("makeGuid".equals(m.getName())) {
                String raw = (String) a[0];
                PSTypeEnum type = (PSTypeEnum) a[1];
                return new PSGuid(type, raw, false);
              }
              return null;
            });
  }

  private static IPSSiteManager mockSiteManager(
      IPSGuid expectedGuid, IPSSite siteByGuid, String expectedName, IPSSite siteByName) {
    return (IPSSiteManager)
        Proxy.newProxyInstance(
            IPSSiteManager.class.getClassLoader(),
            new Class<?>[] {IPSSiteManager.class},
            (p, m, a) -> {
              if ("findSite".equals(m.getName()) && a != null && a.length == 1) {
                if (a[0] instanceof IPSGuid) {
                  return expectedGuid != null && expectedGuid.equals(a[0]) ? siteByGuid : null;
                }
                if (a[0] instanceof String) {
                  return expectedName != null && expectedName.equals(a[0]) ? siteByName : null;
                }
              }
              return null;
            });
  }
}
