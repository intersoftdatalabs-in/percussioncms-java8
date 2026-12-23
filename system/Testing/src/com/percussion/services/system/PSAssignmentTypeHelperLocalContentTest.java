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
package com.percussion.services.system;

import static org.junit.Assert.assertEquals;

import com.percussion.services.catalog.PSTypeEnum;
import com.percussion.services.guidmgr.data.PSGuid;
import com.percussion.services.workflow.data.PSAdhocTypeEnum;
import com.percussion.services.workflow.data.PSAssignedRole;
import com.percussion.services.workflow.data.PSAssignmentTypeEnum;
import com.percussion.services.workflow.data.PSState;
import com.percussion.services.workflow.data.PSWorkflow;
import com.percussion.services.workflow.data.PSWorkflowRole;
import com.percussion.utils.testing.UnitTest;
import com.percussion.workflow.PSWorkFlowUtils;
import java.sql.SQLException;
import java.util.Collections;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.experimental.categories.Category;

/** Unit tests for {@link PSAssignmentTypeHelper} handling of the {@code LocalContent} workflow. */
@Category(UnitTest.class)
public class PSAssignmentTypeHelperLocalContentTest {

  private static final int COMMUNITY_ID = 10;
  private static final int OTHER_COMMUNITY_ID = 20;

  @Before
  public void setUp() {
    PSAssignmentTypeHelper.setFilterAssignedRolesByCommnity(false);
  }

  @After
  public void tearDown() {
    PSAssignmentTypeHelper.setFilterAssignedRolesByCommnity(true);
  }

  @Test
  public void testLocalContentUnmappedRoleGetsAssigneeInSameCommunity() throws SQLException {
    PSWorkflow wf = buildWorkflow(PSWorkFlowUtils.LOCAL_WORKFLOW_NAME, 2L);
    PSState draft = wf.getInitialState();

    PSAssignmentTypeHelper helper =
        new PSAssignmentTypeHelper(
            "ldapEditor",
            Collections.singletonList("CustomLdapEditorRole"),
            COMMUNITY_ID,
            null,
            null);
    PSAssignmentTypeEnum type = helper.getAssignmentType(wf, draft, COMMUNITY_ID, null);

    assertEquals(PSAssignmentTypeEnum.ASSIGNEE, type);
  }

  @Test
  public void testLocalContentReaderRolePromotedToAssigneeInSameCommunity() throws SQLException {
    PSWorkflow wf = buildWorkflow(PSWorkFlowUtils.LOCAL_WORKFLOW_NAME, 2L);
    PSState draft = wf.getInitialState();

    PSAssignmentTypeHelper helper =
        new PSAssignmentTypeHelper(
            "ldapEditor", Collections.singletonList("ReaderRole"), COMMUNITY_ID, null, null);
    PSAssignmentTypeEnum type = helper.getAssignmentType(wf, draft, COMMUNITY_ID, null);

    assertEquals(PSAssignmentTypeEnum.ASSIGNEE, type);
  }

  @Test
  public void testLocalContentDifferentCommunityDowngradedToReader() throws SQLException {
    PSWorkflow wf = buildWorkflow(PSWorkFlowUtils.LOCAL_WORKFLOW_NAME, 2L);
    PSState draft = wf.getInitialState();

    PSAssignmentTypeHelper helper =
        new PSAssignmentTypeHelper(
            "ldapEditor",
            Collections.singletonList("CustomLdapEditorRole"),
            COMMUNITY_ID,
            null,
            null);
    PSAssignmentTypeEnum type = helper.getAssignmentType(wf, draft, OTHER_COMMUNITY_ID, null);

    assertEquals(PSAssignmentTypeEnum.READER, type);
  }

  @Test
  public void testLocalContentAdminRetainsAdmin() throws SQLException {
    PSWorkflow wf = buildWorkflow(PSWorkFlowUtils.LOCAL_WORKFLOW_NAME, 2L);
    PSState draft = wf.getInitialState();

    PSAssignmentTypeHelper helper =
        new PSAssignmentTypeHelper(
            "adminUser", Collections.singletonList("Admin"), COMMUNITY_ID, null, null);
    PSAssignmentTypeEnum type = helper.getAssignmentType(wf, draft, COMMUNITY_ID, null);

    assertEquals(PSAssignmentTypeEnum.ADMIN, type);
  }

  @Test
  public void testLocalContentNoRolesRemainsNone() throws SQLException {
    PSWorkflow wf = buildWorkflow(PSWorkFlowUtils.LOCAL_WORKFLOW_NAME, 2L);
    PSState draft = wf.getInitialState();

    PSAssignmentTypeHelper helper =
        new PSAssignmentTypeHelper("noRoleUser", Collections.emptyList(), COMMUNITY_ID, null, null);
    PSAssignmentTypeEnum type = helper.getAssignmentType(wf, draft, COMMUNITY_ID, null);

    assertEquals(PSAssignmentTypeEnum.NONE, type);
  }

  @Test
  public void testNonLocalContentUnmappedRoleRemainsNone() throws SQLException {
    PSWorkflow wf = buildWorkflow("CustomWorkflow", 100L);
    PSState draft = wf.getInitialState();

    PSAssignmentTypeHelper helper =
        new PSAssignmentTypeHelper(
            "ldapEditor",
            Collections.singletonList("CustomLdapEditorRole"),
            COMMUNITY_ID,
            null,
            null);
    PSAssignmentTypeEnum type = helper.getAssignmentType(wf, draft, COMMUNITY_ID, null);

    assertEquals(PSAssignmentTypeEnum.NONE, type);
  }

  private static PSWorkflow buildWorkflow(String name, long wfId) {
    PSWorkflow wf = new PSWorkflow();
    wf.setName(name);
    wf.setGUID(new PSGuid(PSTypeEnum.WORKFLOW, wfId));
    wf.setAdministratorRole("Admin");

    PSWorkflowRole adminRole = new PSWorkflowRole();
    adminRole.setName("Admin");
    adminRole.setGUID(new PSGuid(PSTypeEnum.WORKFLOW_ROLE, 1L));
    adminRole.setWorkflowId(wfId);
    wf.addRole(adminRole);

    PSWorkflowRole readerRole = new PSWorkflowRole();
    readerRole.setName("ReaderRole");
    readerRole.setGUID(new PSGuid(PSTypeEnum.WORKFLOW_ROLE, 2L));
    readerRole.setWorkflowId(wfId);
    wf.addRole(readerRole);

    PSState draft = new PSState();
    draft.setName("Draft");
    draft.setGUID(new PSGuid(PSTypeEnum.WORKFLOW_STATE, 1L));
    draft.setWorkflowId(wfId);
    draft.setSortOrder(0);

    PSAssignedRole assignedAdmin = new PSAssignedRole();
    assignedAdmin.setGUID(adminRole.getGUID());
    assignedAdmin.setStateId(1L);
    assignedAdmin.setWorkflowId(wfId);
    assignedAdmin.setAssignmentType(PSAssignmentTypeEnum.ADMIN);
    assignedAdmin.setAdhocType(PSAdhocTypeEnum.DISABLED);
    assignedAdmin.setDoNotify(false);
    draft.addAssignedRole(assignedAdmin);

    PSAssignedRole assignedReader = new PSAssignedRole();
    assignedReader.setGUID(readerRole.getGUID());
    assignedReader.setStateId(1L);
    assignedReader.setWorkflowId(wfId);
    assignedReader.setAssignmentType(PSAssignmentTypeEnum.READER);
    assignedReader.setAdhocType(PSAdhocTypeEnum.DISABLED);
    assignedReader.setDoNotify(false);
    draft.addAssignedRole(assignedReader);

    wf.addState(draft);
    wf.setInitialStateId(1L);
    return wf;
  }
}
