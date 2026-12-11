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
package com.percussion.pathmanagement.service.impl;

import static org.junit.Assert.assertEquals;

import com.percussion.designmanagement.service.impl.PSFileSystemService;
import com.percussion.pathmanagement.data.PSPathItem;
import com.percussion.share.dao.IPSFolderHelper;
import java.io.File;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.List;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class PSWebResourcesPathItemServiceTest {

  @Rule public TemporaryFolder tempFolder = new TemporaryFolder();

  private PSWebResourcesPathItemService service;

  @Before
  public void setUp() throws Exception {
    File webResourcesDir = tempFolder.newFolder("web_resources");
    File themesDir = new File(webResourcesDir, "themes");
    File percussionThemeDir = new File(themesDir, "percussion");
    percussionThemeDir.mkdirs();

    PSFileSystemService fsService = new PSFileSystemService(webResourcesDir.getAbsolutePath());
    fsService.setIncludes(Collections.singletonList("themes"));

    IPSFolderHelper folderHelper =
        (IPSFolderHelper)
            Proxy.newProxyInstance(
                IPSFolderHelper.class.getClassLoader(),
                new Class<?>[] {IPSFolderHelper.class},
                (proxy, method, args) -> {
                  if ("concatPath".equals(method.getName()) && args != null && args.length >= 2) {
                    String base = String.valueOf(args[0]);
                    String b = base.endsWith("/") ? base.substring(0, base.length() - 1) : base;
                    StringBuilder sb = new StringBuilder(b);
                    for (int i = 1; i < args.length; i++) {
                      String seg = String.valueOf(args[i]);
                      if (!seg.startsWith("/")) sb.append('/');
                      sb.append(seg);
                    }
                    return sb.toString();
                  }
                  return null;
                });

    service = new PSWebResourcesPathItemService(folderHelper, fsService, null);
    service.setRootName("web_resources");
  }

  @Test
  public void testFindRootReturnsSlashPathInsteadOfDoubledWebResources() throws Exception {
    PSPathItem root = service.find("/");
    assertEquals("web_resources", root.getName());
    assertEquals("/", root.getPath());
  }

  @Test
  public void testFindChildrenResolvesThemesAndSubfolders() throws Exception {
    List<PSPathItem> rootChildren = service.findChildren("/");
    assertEquals(1, rootChildren.size());
    assertEquals("themes", rootChildren.get(0).getName());
    assertEquals("/themes/", rootChildren.get(0).getPath());

    List<PSPathItem> themeChildren = service.findChildren("/themes/");
    assertEquals(1, themeChildren.size());
    assertEquals("percussion", themeChildren.get(0).getName());
    assertEquals("/themes/percussion/", themeChildren.get(0).getPath());
  }
}
