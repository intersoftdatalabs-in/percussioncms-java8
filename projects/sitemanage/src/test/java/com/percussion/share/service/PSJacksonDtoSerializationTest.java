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
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.percussion.share.service;

import static org.junit.Assert.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.jaxrs.json.JacksonJaxbJsonProvider;
import com.percussion.pathmanagement.data.PSFolderPermission;
import com.percussion.pathmanagement.data.PSPathItem;
import com.percussion.share.data.PSNoContent;
import com.percussion.share.data.PSPagedItemList;
import com.percussion.sitemanage.json.JacksonContextResolver;
import java.io.ByteArrayOutputStream;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.MultivaluedHashMap;
import org.junit.Test;

public class PSJacksonDtoSerializationTest {

  private <T> String writeJson(Class<T> type, T value) throws Exception {
    ObjectMapper mapper = new JacksonContextResolver().getContext(type);
    JacksonJaxbJsonProvider provider =
        new JacksonJaxbJsonProvider(mapper, JacksonJaxbJsonProvider.DEFAULT_ANNOTATIONS);

    assertTrue(
        provider.isWriteable(type, type, new Annotation[0], MediaType.APPLICATION_JSON_TYPE));

    ByteArrayOutputStream out = new ByteArrayOutputStream();
    provider.writeTo(
        value,
        type,
        type,
        new Annotation[0],
        MediaType.APPLICATION_JSON_TYPE,
        new MultivaluedHashMap<>(),
        out);
    return new String(out.toByteArray(), StandardCharsets.UTF_8);
  }

  @Test
  public void testWriteNoContentEmptyAndPopulated() throws Exception {
    String emptyJson = writeJson(PSNoContent.class, new PSNoContent());
    assertTrue(emptyJson.contains("\"NoContent\""));

    PSNoContent populated = new PSNoContent("publish");
    populated.setResult("SUCCESS");
    String popJson = writeJson(PSNoContent.class, populated);
    assertTrue(popJson.contains("\"NoContent\""));
    assertTrue(popJson.contains("\"publish\""));
  }

  @Test
  public void testWritePathItemDefaultAndPopulated() throws Exception {
    String emptyJson = writeJson(PSPathItem.class, new PSPathItem());
    assertTrue(emptyJson.contains("\"PathItem\""));

    PSPathItem item = new PSPathItem();
    item.setId("16777215-101-100");
    item.setName("index.html");
    item.setPath("/Sites/example/index.html");
    item.setFolderPath("//Sites/example");
    item.setFolderPaths(Collections.singletonList("//Sites/example"));
    item.setAccessLevel(PSFolderPermission.Access.WRITE);
    item.setTypeProperty("key", "value");
    item.setRelatedObject(new Object());

    String popJson = writeJson(PSPathItem.class, item);
    assertTrue(popJson.contains("\"PathItem\""));
    assertTrue(popJson.contains("\"index.html\""));
  }

  @Test
  public void testWritePagedItemListEmptyAndPopulated() throws Exception {
    String emptyJson = writeJson(PSPagedItemList.class, new PSPagedItemList());
    assertTrue(emptyJson.contains("\"PagedItemList\""));

    PSPathItem child = new PSPathItem();
    child.setId("16777215-101-101");
    child.setName("page.html");
    PSPagedItemList list = new PSPagedItemList(Collections.singletonList(child), 1, 1);
    String popJson = writeJson(PSPagedItemList.class, list);
    assertTrue(popJson.contains("\"PagedItemList\""));
    assertTrue(popJson.contains("\"page.html\""));
  }
}
