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
package com.percussion.workflow;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.percussion.security.PSEncryptProperties;
import com.percussion.utils.io.PathUtils;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Properties;
import org.apache.commons.lang3.StringUtils;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/** Unit tests for the report-mail sender resolution and credential handling (issue #478). */
public class PSWorkFlowUtilsMailConfigTest {

  private static String savedRxDeployDir;
  private static File savedRxDir;
  private static Properties savedWorkflowProps;

  @BeforeClass
  public static void pointRxDirAtTemp() throws Exception {
    savedRxDeployDir = System.getProperty(PathUtils.DEPLOY_DIR_PROP);
    // Capture the JVM-wide cached value first: another test running earlier in the same
    // Surefire JVM may have resolved it to its own temp dir, which would otherwise shadow
    // the property set below.
    savedRxDir = PathUtils.getRxDir(null);
    savedWorkflowProps = PSWorkFlowUtils.properties;
    File tempRx = Files.createTempDirectory("rxdir-mailtest").toFile();
    tempRx.deleteOnExit();
    System.setProperty(PathUtils.DEPLOY_DIR_PROP, tempRx.getAbsolutePath());
    // Override any cached value so this test is independent of execution order.
    PathUtils.setRxDir(tempRx);
    File workflowDir = new File(tempRx, "rxconfig/Workflow");
    assertTrue(workflowDir.mkdirs());
  }

  @AfterClass
  public static void restoreRxDir() {
    PSWorkFlowUtils.properties = savedWorkflowProps;
    PathUtils.setRxDir(savedRxDir);
    if (savedRxDeployDir == null) {
      System.clearProperty(PathUtils.DEPLOY_DIR_PROP);
    } else {
      System.setProperty(PathUtils.DEPLOY_DIR_PROP, savedRxDeployDir);
    }
  }

  @Test
  public void defaultFromIsPreferred() {
    assertEquals(
        "noreply@example.com",
        PSWorkFlowUtils.resolveSmtpFromAddress(
            "noreply@example.com", "bounce@example.com", "user@example.com", "example.com"));
  }

  @Test
  public void bounceAddressIsFallback() {
    assertEquals(
        "bounce@example.com",
        PSWorkFlowUtils.resolveSmtpFromAddress(null, "bounce@example.com", null, null));
  }

  @Test
  public void usernameFallbackRequiresFullAddress() {
    assertTrue(
        StringUtils.isBlank(
            PSWorkFlowUtils.resolveSmtpFromAddress(null, null, "rxserver", "example.com")));
    assertEquals(
        "auth@example.com",
        PSWorkFlowUtils.resolveSmtpFromAddress(null, null, "auth@example.com", null));
  }

  @Test
  public void blankWhenNothingConfigured() {
    assertTrue(StringUtils.isBlank(PSWorkFlowUtils.resolveSmtpFromAddress(null, null, null, null)));
    assertTrue(StringUtils.isBlank(PSWorkFlowUtils.resolveSmtpFromAddress("  ", " ", null, " ")));
  }

  @Test
  public void bareNameGetsDomainAppended() {
    assertEquals(
        "reports@example.com", PSWorkFlowUtils.appendMailDomainIfMissing("reports", "example.com"));
    assertEquals(
        "reports@example.com",
        PSWorkFlowUtils.appendMailDomainIfMissing("reports", "@example.com"));
    assertEquals(
        "reports@example.com",
        PSWorkFlowUtils.appendMailDomainIfMissing("reports", "  example.com  "));
  }

  @Test
  public void fullAddressAndBlankDomainUntouched() {
    assertEquals("a@b.com", PSWorkFlowUtils.appendMailDomainIfMissing("a@b.com", "other.com"));
    assertEquals("reports", PSWorkFlowUtils.appendMailDomainIfMissing("reports", " "));
    assertEquals("reports", PSWorkFlowUtils.appendMailDomainIfMissing("reports", null));
  }

  @Test
  public void plaintextCredentialIsEncryptedOnDisk() throws Exception {
    File propsFile =
        new File(PathUtils.getRxDir(null), "rxconfig/Workflow/rxworkflow.properties");
    Properties props = new Properties();
    props.setProperty("SMTP_PASSWORD", "plaintext-secret");
    try (OutputStream out = new FileOutputStream(propsFile)) {
      props.store(out, null);
    }
    PSWorkFlowUtils.ensureSmtpCredentialEncrypted();
    Properties reloaded = new Properties();
    try (InputStream in = new FileInputStream(propsFile)) {
      reloaded.load(in);
    }
    String stored = reloaded.getProperty("SMTP_PASSWORD");
    assertTrue(PSEncryptProperties.isEncrypted(stored));
    assertTrue(!stored.contains("plaintext-secret"));
  }
}
