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

package com.percussion.preinstall;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Verifies Windows DTS service installation scripts and {@link MainDTSPreInstall} Ant JVM
 * invocation (issue #508).
 */
class MainDTSPreInstallTest {

  @Test
  void shouldPassInstallDirTempAsJavaIoTmpdirToAntProcess(@TempDir Path tempDir)
      throws IOException {
    Path installDir = Files.createDirectory(tempDir.resolve("cms-install"));
    Path antTempDir = installDir.resolve("temp");
    Path execPath = Files.createDirectory(tempDir.resolve("installer"));
    Path antJar = execPath.resolve("perc-ant-8.1.8-SNAPSHOT.jar");

    ProcessBuilder builder =
        MainDTSPreInstall.buildAntProcessBuilder(
            "java", "true", installDir, antTempDir, antJar, execPath);

    List<String> cmd = builder.command();
    assertTrue(
        cmd.contains("-Djava.io.tmpdir=" + antTempDir.toAbsolutePath()),
        "Ant JVM must set -Djava.io.tmpdir under installDir so rewritten files keep install ACLs");
    assertTrue(cmd.contains("-Dinstall.dir=" + installDir.toAbsolutePath()));
    assertTrue(cmd.contains("-Drxdeploydir=" + installDir.toAbsolutePath()));
    assertTrue(cmd.contains("-Dinstall.prod.dts=true"));
    assertEquals(execPath.toFile(), builder.directory());
  }

  @Test
  void shouldConfigureWindowsDtsServiceScriptsSafely() throws IOException {
    Path rootFiles = resolveModuleDir().resolve(Paths.get("src", "main", "rootFiles"));
    List<String> scripts = Arrays.asList("DTSProductionService.bat", "DTSStagingService.bat");

    for (String name : scripts) {
      Path scriptPath = rootFiles.resolve(name);
      assertTrue(Files.isRegularFile(scriptPath), "Missing script: " + scriptPath);
      String content = new String(Files.readAllBytes(scriptPath), StandardCharsets.UTF_8);

      assertTrue(content.contains("setlocal"), name + " must call setlocal");
      assertTrue(
          content.contains("for /f \"delims==\" %%V in ('set PR_ 2^>nul') do set \"%%V=\""),
          name + " must clear inherited PR_* environment variables");

      int firstClear = content.indexOf("set PR_ 2^>nul");
      int secondClear = content.indexOf("set PR_ 2^>nul", firstClear + 1);
      assertTrue(
          firstClear >= 0 && secondClear > firstClear,
          name + " must clear PR_* both at startup and before //US// updates");

      assertTrue(
          content.contains("%JRE_HOME%\\jre\\bin\\server\\jvm.dll"),
          name + " must resolve bundled JDK 8 jre\\bin\\server\\jvm.dll");
      assertTrue(
          content.contains("%JRE_HOME%\\bin\\server\\jvm.dll"),
          name + " must support standalone bin\\server\\jvm.dll");
      assertTrue(content.contains("set \"PR_JVM=auto\""), name + " must fall back to PR_JVM=auto");

      assertTrue(
          content.contains("-Djava.util.logging.manager=org.apache.logging.log4j.jul.LogManager"),
          name + " must use Log4j2 JUL LogManager");
      assertTrue(
          content.contains("-Dorg.apache.logging.log4j.jul.Log4jLogger.level=OFF"),
          name + " must suppress Log4j2 JUL bridge startup noise");
      assertFalse(
          content.contains("org.apache.juli.ClassLoaderLogManager"),
          name + " must not pass XML config to ClassLoaderLogManager");
      assertFalse(content.contains("PR_JAVA_OPTS"), name + " must not set unused PR_JAVA_OPTS");

      assertTrue(
          content.contains("-Drxdeploydir=%RX_DEPLOY_DIR%"), name + " must pass -Drxdeploydir");
      assertTrue(
          content.contains("-Dhttps.protocols=TLSv1.2"),
          name + " must pass -Dhttps.protocols=TLSv1.2");
      assertTrue(
          content.contains("-Dorg.apache.commons.collections.enableUnsafeSerialization=false"),
          name + " must disable unsafe Commons Collections serialization");
      assertTrue(
          content.contains("*S-1-5-19:(OI)(CI)%~2")
              && content.contains("*S-1-5-19:%~2")
              && content.contains("call :grantPermissions \"%CATALINA_BASE%\" RX")
              && content.contains("for %%D in (logs temp work derbydata) do (")
              && content.contains("call :grantPermissions \"%CATALINA_BASE%\\%%D\" M"),
          name
              + " must create derbydata and grant LocalService (*S-1-5-19) both directory"
              + " inheritance and explicit file permissions");
      assertTrue(
          content.contains("\"//DS//%SERVICE_NAME%\"")
              && content.contains("\"//IS//%SERVICE_NAME%\"")
              && content.contains("\"//US//%SERVICE_NAME%\""),
          name + " must quote Procrun service arguments to support names containing spaces");
      assertTrue(
          content.contains("exit /b %EXIT_CODE%"),
          name + " must return a nonzero exit code on installation or ACL failures");
      assertTrue(content.contains("--JavaHome=\"%JRE_HOME%\""), name + " must quote --JavaHome");
      assertTrue(
          content.contains("--StartPath=\"%CATALINA_HOME%\\bin\""),
          name + " must quote --StartPath");
      assertTrue(
          content.contains("--StopPath=\"%CATALINA_HOME%\\bin\""), name + " must quote --StopPath");
    }
  }

  @Test
  void shouldIsolateEnvironmentInInstallJettyServiceBat() throws IOException {
    Path repoRoot = resolveModuleDir().resolve(Paths.get("..", "..", "..")).normalize();
    Path jettyScript =
        repoRoot.resolve(
            Paths.get("system", "Tools", "jetty", "service", "install-jetty-service.bat"));
    assertTrue(Files.isRegularFile(jettyScript), "Missing script: " + jettyScript);
    String content = new String(Files.readAllBytes(jettyScript), StandardCharsets.UTF_8);

    assertTrue(content.contains("setlocal"), "install-jetty-service.bat must call setlocal");
    assertTrue(
        content.contains("for /f \"delims==\" %%V in ('set PR_ 2^>nul') do set \"%%V=\""),
        "install-jetty-service.bat must clear inherited PR_* variables");
    assertTrue(
        content.contains("%JAVA_HOME%\\jre\\bin\\server\\jvm.dll"),
        "install-jetty-service.bat must resolve bundled JDK 8 jre\\bin\\server\\jvm.dll");
  }

  private static Path resolveModuleDir() {
    File cwd = new File(System.getProperty("user.dir")).getAbsoluteFile();
    if (new File(cwd, "src/main/rootFiles/DTSProductionService.bat").isFile()) {
      return cwd.toPath();
    }
    Path nested =
        cwd.toPath()
            .resolve(
                Paths.get(
                    "deliverytiersuite", "delivery-tier-suite", "delivery-tier-distribution"));
    if (Files.isRegularFile(nested.resolve("src/main/rootFiles/DTSProductionService.bat"))) {
      return nested;
    }
    throw new IllegalStateException("Could not locate delivery-tier-distribution from " + cwd);
  }
}
