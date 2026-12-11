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

package com.percussion.services.assembly.impl.nav;

import static org.junit.Assert.assertEquals;

import com.percussion.cms.objectstore.PSSlotType;
import com.percussion.fastforward.managednav.PSNavException;
import com.percussion.services.assembly.IPSAssemblyService;
import com.percussion.services.assembly.IPSTemplateSlot;
import com.percussion.services.assembly.PSAssemblyException;
import com.percussion.services.catalog.PSTypeEnum;
import com.percussion.services.guidmgr.data.PSGuid;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.Test;

/** Tests of the NavConfig class */
public class PSNavConfigTests {

  @Test
  public void testResolveConfiguredSlotsToleratesMissingLegacySlot() {
    IPSAssemblyService srv = mockAssemblyService("perc.nav.subMenu");
    List<PSSlotType> slots =
        PSNavSlotResolver.resolveConfiguredSlots(
            srv, Arrays.asList("perc.nav.subMenu", "rffNavSubmenu"), "menu");

    assertEquals(1, slots.size());
    assertEquals("perc.nav.subMenu", slots.get(0).getSlotName());
  }

  @Test(expected = PSNavException.class)
  public void testResolveConfiguredSlotsThrowsWhenNoConfiguredSlotsExist() {
    IPSAssemblyService srv = mockAssemblyService(null);
    PSNavSlotResolver.resolveConfiguredSlots(
        srv, Arrays.asList("perc.nav.subMenu", "rffNavSubmenu"), "menu");
  }

  @Test
  public void testResolveConfiguredSlotsReturnsEmptyWhenSlotNamesEmpty() {
    IPSAssemblyService srv = mockAssemblyService(null);
    List<PSSlotType> slots =
        PSNavSlotResolver.resolveConfiguredSlots(srv, Collections.emptyList(), "menu");

    assertEquals(0, slots.size());
  }

  private static IPSAssemblyService mockAssemblyService(String existingSlotName) {
    IPSTemplateSlot slot =
        existingSlotName == null
            ? null
            : (IPSTemplateSlot)
                Proxy.newProxyInstance(
                    IPSTemplateSlot.class.getClassLoader(),
                    new Class<?>[] {IPSTemplateSlot.class},
                    (p, m, a) -> {
                      String name = m.getName();
                      if ("getGUID".equals(name)) return new PSGuid(PSTypeEnum.SLOT, 516L);
                      if ("getSlottypeEnum".equals(name)) return IPSTemplateSlot.SlotType.REGULAR;
                      if ("isSystemSlot".equals(name)) return false;
                      if ("getName".equals(name)) return existingSlotName;
                      if ("getSlotAssociations".equals(name)) return Collections.emptyList();
                      return null;
                    });

    return (IPSAssemblyService)
        Proxy.newProxyInstance(
            IPSAssemblyService.class.getClassLoader(),
            new Class<?>[] {IPSAssemblyService.class},
            (p, m, a) -> {
              if ("findSlotByName".equals(m.getName())) {
                String requested = (String) a[0];
                if (existingSlotName != null && existingSlotName.equals(requested)) {
                  return slot;
                }
                throw new PSAssemblyException(1, "The slot specified by " + requested + " was not found");
              }
              return null;
            });
  }
}
