package com.percussion.share.dao;

import static org.junit.Assert.assertNull;

import com.percussion.pagemanagement.data.PSResourceDefinitionGroup;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Set;
import org.junit.Test;

/** Issue #542: blank/whitespace-only xml files must be skipped without an ERROR on startup. */
public class PSXmlFileDataRepositoryBlankTest {

  private static class TestRepo extends PSXmlFileDataRepository<Object, PSResourceDefinitionGroup> {
    TestRepo() {
      super(PSResourceDefinitionGroup.class);
    }

    @Override
    protected Object update(Set<PSFileEntry> files) {
      return new Object();
    }

    PSResourceDefinitionGroup parse(PSFileEntry entry) throws Exception {
      return fileToObject(entry);
    }
  }

  @Test
  public void unmarshalBlankReturnsNullWithoutError() {
    assertNull(PSSerializerUtils.unmarshal("", PSResourceDefinitionGroup.class));
    assertNull(PSSerializerUtils.unmarshal(" ", PSResourceDefinitionGroup.class));
    assertNull(PSSerializerUtils.unmarshal("\n", PSResourceDefinitionGroup.class));
    assertNull(PSSerializerUtils.unmarshal(null, PSResourceDefinitionGroup.class));
  }

  @Test
  public void fileToObjectBlankFileReturnsNull() throws Exception {
    File blank = File.createTempFile("mwbaMayankWbA", ".xml");
    blank.deleteOnExit();
    Files.write(blank.toPath(), " ".getBytes(StandardCharsets.UTF_8));

    TestRepo repo = new TestRepo();
    PSFileDataRepository.PSFileEntry entry =
        new PSFileDataRepository.PSFileEntry(
            "mwbaMayankWbA", blank.getAbsolutePath(), blank.lastModified());
    assertNull(repo.parse(entry));
  }
}
