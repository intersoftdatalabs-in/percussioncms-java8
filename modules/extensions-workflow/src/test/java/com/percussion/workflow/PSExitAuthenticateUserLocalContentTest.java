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
package com.percussion.workflow;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.percussion.utils.testing.UnitTest;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;
import org.junit.experimental.categories.Category;

/**
 * Unit tests for {@link PSWorkFlowUtils#isLocalContentWorkflow(String)} and {@link
 * PSExitAuthenticateUser}.
 */
@Category(UnitTest.class)
public class PSExitAuthenticateUserLocalContentTest {

  @Test
  public void testIsLocalContentWorkflow() {
    assertTrue(PSWorkFlowUtils.isLocalContentWorkflow("LocalContent"));
    assertTrue(PSWorkFlowUtils.isLocalContentWorkflow("localcontent"));
    assertTrue(PSWorkFlowUtils.isLocalContentWorkflow("  LocalContent  "));
    assertFalse(PSWorkFlowUtils.isLocalContentWorkflow(null));
    assertFalse(PSWorkFlowUtils.isLocalContentWorkflow(""));
    assertFalse(PSWorkFlowUtils.isLocalContentWorkflow("   "));
    assertFalse(PSWorkFlowUtils.isLocalContentWorkflow("Standard Workflow"));
  }

  @Test
  public void testIsLocalContentAuthorized() throws SQLException {
    IPSWorkflowAppsContext localCtx = new StubWorkflowAppsContext("LocalContent");
    IPSWorkflowAppsContext customCtx = new StubWorkflowAppsContext("CustomWorkflow");

    assertTrue(PSExitAuthenticateUser.isLocalContentAuthorized(localCtx, "CustomLdapEditor"));
    assertFalse(PSExitAuthenticateUser.isLocalContentAuthorized(localCtx, ""));
    assertFalse(PSExitAuthenticateUser.isLocalContentAuthorized(localCtx, "   "));
    assertFalse(PSExitAuthenticateUser.isLocalContentAuthorized(localCtx, null));
    assertFalse(PSExitAuthenticateUser.isLocalContentAuthorized(customCtx, "CustomLdapEditor"));
    assertFalse(PSExitAuthenticateUser.isLocalContentAuthorized(null, "CustomLdapEditor"));
  }

  @Test
  public void testParseRoleNames() {
    assertEquals(
        Collections.singletonList("CustomEditor"),
        PSExitAuthenticateUser.parseRoleNames("CustomEditor"));
    assertEquals(
        Arrays.asList("RoleOne", "RoleTwo", "RoleThree"),
        PSExitAuthenticateUser.parseRoleNames(" RoleOne , RoleTwo , , RoleThree "));
    assertEquals(Collections.emptyList(), PSExitAuthenticateUser.parseRoleNames(""));
    assertEquals(Collections.emptyList(), PSExitAuthenticateUser.parseRoleNames(" ,  , "));
    assertEquals(Collections.emptyList(), PSExitAuthenticateUser.parseRoleNames(null));
  }

  private static class StubWorkflowAppsContext implements IPSWorkflowAppsContext {
    private final String workflowName;

    StubWorkflowAppsContext(String workflowName) {
      this.workflowName = workflowName;
    }

    @Override
    public int getWorkFlowAppID() {
      return 2;
    }

    @Override
    public String getWorkFlowAppName() {
      return workflowName;
    }

    @Override
    public String getWorkFlowAppDescription() {
      return "";
    }

    @Override
    public String getWorkFlowAdministrator() {
      return "Admin";
    }

    @Override
    public int getWorkFlowInitialStateID() {
      return 1;
    }
  }
}
