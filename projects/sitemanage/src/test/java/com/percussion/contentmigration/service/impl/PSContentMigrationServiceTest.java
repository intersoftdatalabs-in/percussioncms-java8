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

package com.percussion.contentmigration.service.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.percussion.assetmanagement.service.IPSAssetService;
import com.percussion.contentmigration.service.PSContentMigrationException;
import com.percussion.itemmanagement.service.IPSItemWorkflowService;
import com.percussion.pagemanagement.assembler.IPSRenderAssemblyBridge;
import com.percussion.pagemanagement.data.PSPage;
import com.percussion.pagemanagement.data.PSTemplate;
import com.percussion.pagemanagement.service.IPSPageService;
import com.percussion.pagemanagement.service.IPSPageTemplateService;
import com.percussion.pagemanagement.service.IPSTemplateService;
import com.percussion.queue.IPSPageImportQueue;
import com.percussion.services.guidmgr.IPSGuidManager;
import com.percussion.share.service.IPSDataService.DataServiceSaveException;
import com.percussion.share.service.IPSNameGenerator;
import java.util.Arrays;
import java.util.Collections;
import org.jmock.Expectations;
import org.jmock.Mockery;
import org.jmock.integration.junit4.JMock;
import org.jmock.integration.junit4.JUnit4Mockery;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(JMock.class)
public class PSContentMigrationServiceTest {

  private static final String TEMPLATE_ID = "16777215-101-2541";
  private static final String PAGE_1 = "16777215-101-23310";
  private static final String PAGE_2 = "16777215-101-23311";

  private Mockery context = new JUnit4Mockery();
  private IPSPageService pageService;
  private IPSRenderAssemblyBridge renderAssemblyBridge;
  private IPSTemplateService templateService;
  private IPSAssetService assetService;
  private IPSItemWorkflowService itemWorkflowService;
  private IPSNameGenerator nameGenerator;
  private IPSPageImportQueue pageImportQueue;
  private IPSPageTemplateService pageTemplateService;
  private IPSGuidManager guidMgr;
  private PSContentMigrationService service;

  private PSTemplate template;
  private PSPage page1;
  private PSPage page2;

  @Before
  public void setUp() {
    pageService = context.mock(IPSPageService.class);
    renderAssemblyBridge = context.mock(IPSRenderAssemblyBridge.class);
    templateService = context.mock(IPSTemplateService.class);
    assetService = context.mock(IPSAssetService.class);
    itemWorkflowService = context.mock(IPSItemWorkflowService.class);
    nameGenerator = context.mock(IPSNameGenerator.class);
    pageImportQueue = context.mock(IPSPageImportQueue.class);
    pageTemplateService = context.mock(IPSPageTemplateService.class);
    guidMgr = context.mock(IPSGuidManager.class);

    service =
        new PSContentMigrationService(
            pageService,
            renderAssemblyBridge,
            templateService,
            assetService,
            itemWorkflowService,
            nameGenerator,
            pageImportQueue,
            pageTemplateService,
            guidMgr);

    template = new PSTemplate();
    template.setId(TEMPLATE_ID);
    template.setContentMigrationVersion("1");

    page1 = new PSPage();
    page1.setId(PAGE_1);
    page1.setTemplateContentMigrationVersion("0");

    page2 = new PSPage();
    page2.setId(PAGE_2);
    page2.setTemplateContentMigrationVersion("0");
  }

  @Test
  public void testMigrateSameTemplateChanges_continuesAfterPageValidationError() throws Exception {
    context.checking(
        new Expectations() {
          {
            oneOf(renderAssemblyBridge).renderTemplate(TEMPLATE_ID, true);
            will(returnValue("<div class=\"perc-region\"></div>"));
            oneOf(templateService).load(TEMPLATE_ID);
            will(returnValue(template));

            oneOf(pageService).load(PAGE_1);
            will(returnValue(page1));
            oneOf(itemWorkflowService).isCheckedOutToSomeoneElse(PAGE_1);
            will(returnValue(false));
            oneOf(itemWorkflowService).isCheckedOutToCurrentUser(PAGE_1);
            will(returnValue(false));
            oneOf(itemWorkflowService).checkOut(PAGE_1);
            oneOf(assetService).getWidgetAssetCriteria(TEMPLATE_ID, false);
            will(returnValue(Collections.emptyList()));
            oneOf(assetService).getWidgetAssetCriteria(PAGE_1, true);
            will(returnValue(Collections.emptyList()));
            oneOf(pageService).updateMigrationEmptyWidgetFlag(PAGE_1, false);
            oneOf(pageService).updateTemplateMigrationVersion(PAGE_1);
            will(throwException(new DataServiceSaveException("Invalid sys_title")));
            oneOf(itemWorkflowService).checkIn(PAGE_1);

            oneOf(pageService).load(PAGE_2);
            will(returnValue(page2));
            oneOf(itemWorkflowService).isCheckedOutToSomeoneElse(PAGE_2);
            will(returnValue(false));
            oneOf(itemWorkflowService).isCheckedOutToCurrentUser(PAGE_2);
            will(returnValue(false));
            oneOf(itemWorkflowService).checkOut(PAGE_2);
            oneOf(assetService).getWidgetAssetCriteria(TEMPLATE_ID, false);
            will(returnValue(Collections.emptyList()));
            oneOf(assetService).getWidgetAssetCriteria(PAGE_2, true);
            will(returnValue(Collections.emptyList()));
            oneOf(pageService).updateMigrationEmptyWidgetFlag(PAGE_2, false);
            oneOf(pageService).updateTemplateMigrationVersion(PAGE_2);
            oneOf(itemWorkflowService).checkIn(PAGE_2);
          }
        });

    try {
      service.migrateSameTemplateChanges(TEMPLATE_ID, Arrays.asList(PAGE_1, PAGE_2));
      fail("Expected PSContentMigrationException");
    } catch (PSContentMigrationException e) {
      assertEquals(1, e.getFailedItems().size());
      assertTrue(e.getFailedItems().containsKey(PAGE_1));
      assertFalse(e.getFailedItems().containsKey(PAGE_2));
    }
  }

  @Test
  public void testMigrateContentOnTemplateChange_continuesAfterPageError() throws Exception {
    context.checking(
        new Expectations() {
          {
            oneOf(renderAssemblyBridge).renderTemplate(TEMPLATE_ID, true);
            will(returnValue("<div class=\"perc-region\"></div>"));
            oneOf(templateService).load(TEMPLATE_ID);
            will(returnValue(template));

            oneOf(itemWorkflowService).isCheckedOutToSomeoneElse(PAGE_1);
            will(returnValue(false));
            oneOf(itemWorkflowService).isCheckedOutToCurrentUser(PAGE_1);
            will(returnValue(false));
            oneOf(itemWorkflowService).checkOut(PAGE_1);
            oneOf(pageTemplateService).changeTemplate(PAGE_1, TEMPLATE_ID);
            will(throwException(new DataServiceSaveException("Invalid sys_title")));
            oneOf(itemWorkflowService).checkIn(PAGE_1);

            oneOf(itemWorkflowService).isCheckedOutToSomeoneElse(PAGE_2);
            will(returnValue(false));
            oneOf(itemWorkflowService).isCheckedOutToCurrentUser(PAGE_2);
            will(returnValue(false));
            oneOf(itemWorkflowService).checkOut(PAGE_2);
            oneOf(pageTemplateService).changeTemplate(PAGE_2, TEMPLATE_ID);
            oneOf(assetService).getWidgetAssetCriteria(TEMPLATE_ID, false);
            will(returnValue(Collections.emptyList()));
            oneOf(assetService).getWidgetAssetCriteria(PAGE_2, true);
            will(returnValue(Collections.emptyList()));
            oneOf(itemWorkflowService).checkIn(PAGE_2);
          }
        });

    try {
      service.migrateContentOnTemplateChange(TEMPLATE_ID, null, Arrays.asList(PAGE_1, PAGE_2));
      fail("Expected PSContentMigrationException");
    } catch (PSContentMigrationException e) {
      assertEquals(1, e.getFailedItems().size());
      assertTrue(e.getFailedItems().containsKey(PAGE_1));
      assertFalse(e.getFailedItems().containsKey(PAGE_2));
    }
  }

  @Test
  public void testMigrateSameTemplateChanges_allPagesSucceed() throws Exception {
    context.checking(
        new Expectations() {
          {
            oneOf(renderAssemblyBridge).renderTemplate(TEMPLATE_ID, true);
            will(returnValue("<div class=\"perc-region\"></div>"));
            oneOf(templateService).load(TEMPLATE_ID);
            will(returnValue(template));

            oneOf(pageService).load(PAGE_1);
            will(returnValue(page1));
            oneOf(itemWorkflowService).isCheckedOutToSomeoneElse(PAGE_1);
            will(returnValue(false));
            oneOf(itemWorkflowService).isCheckedOutToCurrentUser(PAGE_1);
            will(returnValue(false));
            oneOf(itemWorkflowService).checkOut(PAGE_1);
            oneOf(assetService).getWidgetAssetCriteria(TEMPLATE_ID, false);
            will(returnValue(Collections.emptyList()));
            oneOf(assetService).getWidgetAssetCriteria(PAGE_1, true);
            will(returnValue(Collections.emptyList()));
            oneOf(pageService).updateMigrationEmptyWidgetFlag(PAGE_1, false);
            oneOf(pageService).updateTemplateMigrationVersion(PAGE_1);
            oneOf(itemWorkflowService).checkIn(PAGE_1);

            oneOf(pageService).load(PAGE_2);
            will(returnValue(page2));
            oneOf(itemWorkflowService).isCheckedOutToSomeoneElse(PAGE_2);
            will(returnValue(false));
            oneOf(itemWorkflowService).isCheckedOutToCurrentUser(PAGE_2);
            will(returnValue(false));
            oneOf(itemWorkflowService).checkOut(PAGE_2);
            oneOf(assetService).getWidgetAssetCriteria(TEMPLATE_ID, false);
            will(returnValue(Collections.emptyList()));
            oneOf(assetService).getWidgetAssetCriteria(PAGE_2, true);
            will(returnValue(Collections.emptyList()));
            oneOf(pageService).updateMigrationEmptyWidgetFlag(PAGE_2, false);
            oneOf(pageService).updateTemplateMigrationVersion(PAGE_2);
            oneOf(itemWorkflowService).checkIn(PAGE_2);
          }
        });

    service.migrateSameTemplateChanges(TEMPLATE_ID, Arrays.asList(PAGE_1, PAGE_2));
  }
}
