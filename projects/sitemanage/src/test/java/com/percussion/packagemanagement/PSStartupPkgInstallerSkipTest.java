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
package com.percussion.packagemanagement;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import org.apache.commons.io.FileUtils;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Issue #515: the startup package installer records a SHA-256 sidecar after a successful install so
 * an unchanged archive is not reinstalled on the next upgrade.
 */
public class PSStartupPkgInstallerSkipTest {

  @Rule public TemporaryFolder temporaryFolder = new TemporaryFolder();

  @Test
  public void testAlreadyInstalled515() throws Exception {
    File pkgFile = new File(temporaryFolder.getRoot(), "perc.test.ppkg");
    FileUtils.writeStringToFile(pkgFile, "package-content-v1", StandardCharsets.UTF_8);

    // No sidecar yet -> must install.
    assertFalse(PSStartupPkgInstaller.isAlreadyInstalled(pkgFile));

    assertEquals(
        "perc.test.ppkg" + PSStartupPkgInstaller.INSTALLED_HASH_SUFFIX,
        PSStartupPkgInstaller.getInstalledHashFile(pkgFile).getName());

    PSStartupPkgInstaller.recordInstalled(pkgFile);
    assertTrue(PSStartupPkgInstaller.getInstalledHashFile(pkgFile).isFile());
    assertTrue(PSStartupPkgInstaller.isAlreadyInstalled(pkgFile));

    // Archive changed (new shipped package) -> must install again.
    FileUtils.writeStringToFile(pkgFile, "package-content-v2", StandardCharsets.UTF_8);
    assertFalse(PSStartupPkgInstaller.isAlreadyInstalled(pkgFile));

    // Record again, then remove the sidecar -> must install again (fail safe).
    PSStartupPkgInstaller.recordInstalled(pkgFile);
    assertTrue(PSStartupPkgInstaller.isAlreadyInstalled(pkgFile));
    assertTrue(PSStartupPkgInstaller.getInstalledHashFile(pkgFile).delete());
    assertFalse(PSStartupPkgInstaller.isAlreadyInstalled(pkgFile));

    // Missing archive -> never skip.
    assertFalse(
        PSStartupPkgInstaller.isAlreadyInstalled(
            new File(temporaryFolder.getRoot(), "missing.ppkg")));

    // Null archive -> never skip, and record/delete are no-ops (review on #612: no NPE).
    assertFalse(PSStartupPkgInstaller.isAlreadyInstalled(null));
    PSStartupPkgInstaller.recordInstalled(null);
    PSStartupPkgInstaller.deleteInstalledRecord(null);
  }

  @Test
  public void testDeleteInstalledRecord515() throws Exception {
    File pkgFile = new File(temporaryFolder.getRoot(), "uninstall.ppkg");
    FileUtils.writeStringToFile(pkgFile, "package-content", StandardCharsets.UTF_8);

    PSStartupPkgInstaller.recordInstalled(pkgFile);
    assertTrue(PSStartupPkgInstaller.isAlreadyInstalled(pkgFile));

    // Review on #612: uninstalling must drop the sidecar so a later PENDING re-add installs.
    PSStartupPkgInstaller.deleteInstalledRecord(pkgFile);
    assertFalse(PSStartupPkgInstaller.getInstalledHashFile(pkgFile).exists());
    assertFalse(PSStartupPkgInstaller.isAlreadyInstalled(pkgFile));

    // Deleting when no sidecar exists is a no-op.
    PSStartupPkgInstaller.deleteInstalledRecord(pkgFile);
  }

  @Test
  public void testComputeSha256IsDeterministic515() throws Exception {
    File pkgFile = new File(temporaryFolder.getRoot(), "deterministic.ppkg");
    FileUtils.writeStringToFile(pkgFile, "abc", StandardCharsets.UTF_8);

    String hash = PSStartupPkgInstaller.computeSha256(pkgFile);
    assertEquals(hash, PSStartupPkgInstaller.computeSha256(pkgFile));
    // SHA-256 of "abc" (well-known test vector).
    assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hash);
  }
}
