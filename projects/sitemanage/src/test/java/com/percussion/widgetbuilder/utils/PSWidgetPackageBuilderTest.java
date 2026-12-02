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
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.percussion.widgetbuilder.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.apache.commons.io.IOUtils;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Unit tests for {@link PSWidgetPackageBuilder}. */
public class PSWidgetPackageBuilderTest {

  @Rule public TemporaryFolder tempFolder = new TemporaryFolder();

  @Test
  public void testGeneratePackageEntriesAtArchiveRoot() throws Exception {
    File srcZip =
        createTemplateZip(
            "percWidgetTemplate.xml",
            "ContentType-668/percWidgetTemplate.schemaDef.contentType",
            "ContentType-668/percWidgetTemplate.itemDef.contentType",
            "sys__UserDependency--rxconfig_Resources_percWidgetTemplate-xml/percWidgetTemplate.xml",
            "AclDef-1/percWidgetTemplate.contentType.aclDef");

    File tmpDir = tempFolder.newFolder("staging");
    File tgtDir = tempFolder.newFolder("packages");

    PSWidgetPackageBuilder builder = new PSWidgetPackageBuilder(srcZip, tmpDir);
    List<IPSWidgetFileTransformer> transformers = new ArrayList<>();
    // Simulates PSContentTypeFileTransformer and PSResourceFileTransformer (no-op transformPath)
    transformers.add(
        new StubTransformer() {
          @Override
          public boolean handleFile(File file) {
            String name = file.getName();
            return name.endsWith(".contentType")
                || (file.getParentFile() != null
                    && file.getParentFile()
                        .getName()
                        .startsWith("sys__UserDependency--rxconfig_Resources_"));
          }
        });
    // Simulates PSAclFileTransformer (remaps parent directory under rootDir)
    transformers.add(
        new StubTransformer() {
          @Override
          public boolean handleFile(File file) {
            return file.getName().endsWith(".aclDef");
          }

          @Override
          public File transformPath(File file, PSWidgetPackageSpec packageSpec) {
            File aclDir = new File(file.getParentFile().getParentFile(), "AclDef-999");
            return new File(aclDir, file.getName());
          }
        });
    builder.setFileTransformers(transformers);

    PSWidgetPackageSpec spec =
        new PSWidgetPackageSpec("mwba", "www.example.com", "mayankWbA", "desc", "1.0.0", "8.1.0");
    File ppkg = builder.generatePackage(tgtDir, spec);
    assertTrue(ppkg.exists());

    Set<String> expectedEntries =
        new HashSet<>(
            Arrays.asList(
                spec.getFullWidgetName() + ".xml",
                "ContentType-668/" + spec.getFullWidgetName() + ".schemaDef.contentType",
                "ContentType-668/" + spec.getFullWidgetName() + ".itemDef.contentType",
                "sys__UserDependency--rxconfig_Resources_"
                    + spec.getFullWidgetName()
                    + "-xml/"
                    + spec.getFullWidgetName()
                    + ".xml",
                "AclDef-999/" + spec.getFullWidgetName() + ".contentType.aclDef"));

    Set<String> actualEntries = new HashSet<>();
    try (ZipFile zipFile = new ZipFile(ppkg)) {
      Enumeration<? extends ZipEntry> entries = zipFile.entries();
      while (entries.hasMoreElements()) {
        actualEntries.add(entries.nextElement().getName());
      }
    }

    assertEquals(expectedEntries, actualEntries);
  }

  @Test
  public void testTransformPathEscapeRejected() throws Exception {
    assertTransformPathEscapeRejected(tempFolder.newFile("outside.aclDef"));
    File srcZip = createTemplateZip("AclDef-1/percWidgetTemplate.contentType.aclDef");
    File tmpDir = tempFolder.newFolder("staging-traversal");
    File tgtDir = tempFolder.newFolder("packages-traversal");
    PSWidgetPackageBuilder builder = new PSWidgetPackageBuilder(srcZip, tmpDir);
    builder.setFileTransformers(
        Arrays.<IPSWidgetFileTransformer>asList(
            new StubTransformer() {
              @Override
              public boolean handleFile(File file) {
                return file.getName().endsWith(".aclDef");
              }

              @Override
              public File transformPath(File file, PSWidgetPackageSpec packageSpec) {
                return new File(file.getParentFile(), "../../outside.aclDef");
              }
            }));

    PSWidgetPackageSpec spec =
        new PSWidgetPackageSpec("mwba", "www.example.com", "mayankWbA", "desc", "1.0.0", "8.1.0");
    try {
      builder.generatePackage(tgtDir, spec);
      fail("Expected PSWidgetPackageBuilderException for traversal path");
    } catch (PSWidgetPackageBuilderException expected) {
      assertTrue(expected.getCause() instanceof SecurityException);
    }
  }

  private void assertTransformPathEscapeRejected(final File escapedTarget) throws Exception {
    File srcZip = createTemplateZip("AclDef-1/percWidgetTemplate.contentType.aclDef");
    File tmpDir = tempFolder.newFolder("staging-abs");
    File tgtDir = tempFolder.newFolder("packages-abs");
    PSWidgetPackageBuilder builder = new PSWidgetPackageBuilder(srcZip, tmpDir);
    builder.setFileTransformers(
        Arrays.<IPSWidgetFileTransformer>asList(
            new StubTransformer() {
              @Override
              public boolean handleFile(File file) {
                return file.getName().endsWith(".aclDef");
              }

              @Override
              public File transformPath(File file, PSWidgetPackageSpec packageSpec) {
                return escapedTarget;
              }
            }));

    PSWidgetPackageSpec spec =
        new PSWidgetPackageSpec("mwba", "www.example.com", "mayankWbA", "desc", "1.0.0", "8.1.0");
    try {
      builder.generatePackage(tgtDir, spec);
      fail("Expected PSWidgetPackageBuilderException for escaped path");
    } catch (PSWidgetPackageBuilderException expected) {
      assertTrue(expected.getCause() instanceof SecurityException);
    }
  }

  private File createTemplateZip(String... entryNames) throws IOException {
    File zipFile = tempFolder.newFile("template-" + System.nanoTime() + ".zip");
    try (ZipOutputStream zout = new ZipOutputStream(new FileOutputStream(zipFile))) {
      for (String entryName : entryNames) {
        zout.putNextEntry(new ZipEntry(entryName));
        byte[] content = ("content for " + entryName).getBytes(StandardCharsets.UTF_8);
        zout.write(content);
        zout.closeEntry();
      }
    }
    return zipFile;
  }

  private abstract static class StubTransformer implements IPSWidgetFileTransformer {
    @Override
    public Reader transformFile(File file, Reader reader, PSWidgetPackageSpec packageSpec)
        throws PSWidgetPackageBuilderException {
      try {
        return new StringReader(IOUtils.toString(reader));
      } catch (IOException e) {
        throw new PSWidgetPackageBuilderException("Failed to read test content", e);
      }
    }

    @Override
    public File transformPath(File file, PSWidgetPackageSpec packageSpec)
        throws PSWidgetPackageBuilderException {
      return file;
    }
  }
}
