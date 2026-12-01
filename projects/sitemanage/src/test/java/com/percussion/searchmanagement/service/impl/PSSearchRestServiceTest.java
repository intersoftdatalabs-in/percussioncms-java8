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
package com.percussion.searchmanagement.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.core.JsonGenerationException;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.jaxrs.json.JacksonJaxbJsonProvider;
import com.percussion.searchmanagement.data.PSSearchCriteria;
import com.percussion.share.data.PSItemProperties;
import com.percussion.share.data.PSPagedItemPropertiesList;
import com.percussion.share.validation.PSErrors;
import com.percussion.share.web.service.PSJsonProcessingExceptionMapper;
import com.percussion.sitemanage.json.JacksonContextResolver;
import java.io.ByteArrayOutputStream;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.MultivaluedHashMap;
import javax.ws.rs.core.Response;
import org.junit.Test;

public class PSSearchRestServiceTest {

  @Test
  public void testSanitizeCriteriaEscapesSlashesAndDashes() {
    PSSearchRestService restService = new PSSearchRestService(null, null, null);

    PSSearchCriteria criteria = new PSSearchCriteria();
    criteria.setQuery("people/donna-williams");

    restService.sanitizeCriteria(criteria);

    assertNotNull(criteria.getQuery());
    // In Lucene 8 classic QueryParser.escape(), both / and - should be escaped.
    // So "people/donna-williams" becomes "people\/donna\-williams"
    assertEquals("people\\/donna\\-williams", criteria.getQuery());
  }

  @Test
  public void testSerializePagedItemPropertiesListWithJacksonContextResolver() throws Exception {
    ObjectMapper mapper = new JacksonContextResolver().getContext(PSPagedItemPropertiesList.class);

    PSPagedItemPropertiesList emptyList =
        new PSPagedItemPropertiesList(Collections.emptyList(), 0, 1);
    String emptyJson = mapper.writeValueAsString(emptyList);
    assertTrue(emptyJson.contains("\"PagedItemPropertiesList\""));
    assertTrue(emptyJson.contains("\"childrenInPage\""));
    assertTrue(emptyJson.contains("\"childrenCount\""));
    assertTrue(emptyJson.contains("\"startIndex\""));

    PSPagedItemPropertiesList emptyRoundTrip =
        mapper.readValue(emptyJson, PSPagedItemPropertiesList.class);
    assertNotNull(emptyRoundTrip);
    assertEquals(Integer.valueOf(0), emptyRoundTrip.getChildrenCount());
    assertEquals(Integer.valueOf(1), emptyRoundTrip.getStartIndex());
    assertTrue(emptyRoundTrip.getChildrenInPage().isEmpty());

    PSItemProperties fullItem = createFullItemProperties();
    PSItemProperties sparseItem = new PSItemProperties();
    sparseItem.setId("16777215-101-1002");
    sparseItem.setName("Sparse Item");

    PSPagedItemPropertiesList populatedList =
        new PSPagedItemPropertiesList(Arrays.asList(fullItem, sparseItem), 2, 1);
    String populatedJson = mapper.writeValueAsString(populatedList);
    assertTrue(populatedJson.contains("\"PagedItemPropertiesList\""));
    assertTrue(populatedJson.contains("\"childrenInPage\""));
    assertTrue(populatedJson.contains("\"childrenCount\""));
    assertTrue(populatedJson.contains("\"startIndex\""));
    assertTrue(populatedJson.contains("\"Navigation\""));
    assertTrue(populatedJson.contains("\"Sparse Item\""));

    PSPagedItemPropertiesList roundTrip =
        mapper.readValue(populatedJson, PSPagedItemPropertiesList.class);
    assertNotNull(roundTrip);
    assertEquals(Integer.valueOf(2), roundTrip.getChildrenCount());
    assertEquals(Integer.valueOf(1), roundTrip.getStartIndex());
    assertEquals(2, roundTrip.getChildrenInPage().size());
    assertEquals("Navigation", roundTrip.getChildrenInPage().get(0).getName());
    assertEquals("Sparse Item", roundTrip.getChildrenInPage().get(1).getName());
  }

  @Test
  public void testJacksonJaxbJsonProviderWritesPagedItemPropertiesList() throws Exception {
    ObjectMapper mapper = new JacksonContextResolver().getContext(PSPagedItemPropertiesList.class);
    JacksonJaxbJsonProvider provider =
        new JacksonJaxbJsonProvider(mapper, JacksonJaxbJsonProvider.DEFAULT_ANNOTATIONS);

    assertTrue(
        provider.isWriteable(
            PSPagedItemPropertiesList.class,
            PSPagedItemPropertiesList.class,
            new Annotation[0],
            MediaType.APPLICATION_JSON_TYPE));

    PSPagedItemPropertiesList pagedList =
        new PSPagedItemPropertiesList(Collections.singletonList(createFullItemProperties()), 1, 1);
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    provider.writeTo(
        pagedList,
        PSPagedItemPropertiesList.class,
        PSPagedItemPropertiesList.class,
        new Annotation[0],
        MediaType.APPLICATION_JSON_TYPE,
        new MultivaluedHashMap<>(),
        out);

    String json = new String(out.toByteArray(), StandardCharsets.UTF_8);
    assertTrue(json.contains("\"PagedItemPropertiesList\""));
    assertTrue(json.contains("\"childrenInPage\""));
    assertTrue(json.contains("\"Navigation\""));
  }

  @Test
  public void testJsonProcessingExceptionMapperReturnsServerErrorWithErrors() {
    PSJsonProcessingExceptionMapper mapper = new PSJsonProcessingExceptionMapper();
    Response response =
        mapper.toResponse(
            new JsonGenerationException("test serialization failure", (JsonGenerator) null));

    assertEquals(Response.Status.INTERNAL_SERVER_ERROR.getStatusCode(), response.getStatus());
    assertNotNull(response.getEntity());
    assertTrue(response.getEntity() instanceof PSErrors);
  }

  private PSItemProperties createFullItemProperties() {
    PSItemProperties item = new PSItemProperties();
    item.setId("16777215-101-1001");
    item.setName("Navigation");
    item.setStatus("Pending");
    item.setWorkflow("Default Workflow");
    item.setLastModifier("mayank");
    item.setLastModifiedDate("2026-12-01T10:00:00");
    item.setLastPublishedDate("2026-11-30T10:00:00");
    item.setType("Page");
    item.setPath("/Sites/Example/Navigation");
    item.setSummary("Navigation page summary");
    item.setAuthor("admin1");
    item.setTags(Arrays.asList("nav", "site"));
    item.setCommentsCount(3);
    item.setNewCommentsCount(1);
    item.setSize("12 KB");
    item.setPostDate("2026-11-01T09:00:00");
    item.setScheduledPublishDate("2026-12-02T09:00:00");
    item.setScheduledUnpublishDate("2027-01-01T09:00:00");
    item.setThumbnailPath("/Rhythmyx/rx_resources/images/thumb.png");
    item.setContentPostDateTz("America/New_York");
    return item;
  }
}
