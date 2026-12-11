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

import com.percussion.cms.objectstore.PSSlotType;
import com.percussion.error.PSExceptionUtils;
import com.percussion.fastforward.managednav.PSNavException;
import com.percussion.services.assembly.IPSAssemblyService;
import com.percussion.services.assembly.IPSTemplateSlot;
import com.percussion.services.assembly.PSAssemblyException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Resolves configured navigation slot names, tolerating missing legacy/alternative slot names. */
final class PSNavSlotResolver {

  private static final Logger log = LogManager.getLogger(PSNavConfig.class);

  private PSNavSlotResolver() {}

  static List<PSSlotType> resolveConfiguredSlots(
      IPSAssemblyService srv, Collection<String> slotNames, String slotKind) {
    List<PSSlotType> resolved = new ArrayList<>();
    PSAssemblyException lastError = null;
    for (String s : slotNames) {
      try {
        IPSTemplateSlot slot = srv.findSlotByName(s);
        resolved.add(new PSSlotType(slot));
      } catch (PSAssemblyException e) {
        lastError = e;
        log.debug(
            "Configured {} slot '{}' not found: {}",
            slotKind,
            s,
            PSExceptionUtils.getMessageForLog(e));
      }
    }
    // An empty slotNames collection intentionally returns an empty list; only fail when configured
    // slot names are provided and none resolve.
    if (resolved.isEmpty() && lastError != null) {
      String msg = "Failed to find any " + slotKind + " slot from: " + slotNames;
      log.error("{} Error: {}", msg, PSExceptionUtils.getMessageForLog(lastError));
      throw new PSNavException(msg, lastError);
    }
    return resolved;
  }
}
