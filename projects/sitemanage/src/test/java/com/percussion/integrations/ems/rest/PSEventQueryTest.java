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

package com.percussion.integrations.ems.rest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.percussion.sitemanage.json.JacksonContextResolver;
import java.util.Arrays;
import org.junit.Test;

public class PSEventQueryTest {

  @Test
  public void testDeserializeWrappedPsEventQueryWithJacksonContextResolver() throws Exception {
    ObjectMapper mapper = new JacksonContextResolver().getContext(PSEventQuery.class);
    String json =
        "{\"psEventQuery\":{\"eventName\":\"Orientation\",\"location\":\"Main Hall\","
            + "\"calendars\":[1,2],\"eventTypes\":[10],"
            + "\"startDate\":\"2026-12-10\",\"endDate\":\"2026-12-11\"}}";

    PSEventQuery query = mapper.readValue(json, PSEventQuery.class);

    assertNotNull(query);
    assertEquals("Orientation", query.getEventName());
    assertEquals("Main Hall", query.getLocation());
    assertEquals(Arrays.asList(1, 2), query.getCalendars());
    assertEquals(Arrays.asList(10), query.getEventTypes());
    assertEquals("2026-12-10", query.getStartDate());
    assertEquals("2026-12-11", query.getEndDate());
  }

  @Test
  public void testSerializeWrapsUnderPsEventQuery() throws Exception {
    ObjectMapper mapper = new JacksonContextResolver().getContext(PSEventQuery.class);
    PSEventQuery query = new PSEventQuery();
    query.setEventName("Orientation");
    query.setLocation("Main Hall");

    String json = mapper.writeValueAsString(query);

    assertTrue(json.contains("\"psEventQuery\""));
  }
}
