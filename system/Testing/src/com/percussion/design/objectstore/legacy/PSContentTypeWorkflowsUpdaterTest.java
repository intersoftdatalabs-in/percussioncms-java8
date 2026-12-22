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
package com.percussion.design.objectstore.legacy;

import static org.junit.Assert.assertEquals;

import com.percussion.design.objectstore.PSContentEditor;
import com.percussion.design.objectstore.PSWorkflowInfo;
import java.util.Arrays;
import org.junit.Test;

/** Unit tests for {@link PSContentTypeWorkflowsUpdater#resetDefaultWorkflow(PSContentEditor)}. */
public class PSContentTypeWorkflowsUpdaterTest {

  private static PSContentTypeWorkflowsUpdater updaterWithDefault(final Integer defaultWfId) {
    return new PSContentTypeWorkflowsUpdater() {
      @Override
      Integer getConfiguredDefaultWorkflowId() {
        return defaultWfId;
      }
    };
  }

  @Test
  public void testResetDefaultWorkflowLeavesVisibleDefaultUnchanged() {
    PSContentEditor editor = new PSContentEditor("percNavTree", 315L, 4);
    editor.setWorkflowInfo(
        new PSWorkflowInfo(PSWorkflowInfo.TYPE_INCLUSIONARY, Arrays.asList(2, 4, 6)));

    updaterWithDefault(6).resetDefaultWorkflow(editor);

    assertEquals(4, editor.getWorkflowId());
  }

  @Test
  public void testResetDefaultWorkflowPrefersConfiguredDefaultWhenVisible() {
    PSContentEditor editor = new PSContentEditor("percNavTree", 315L, 4);
    editor.setWorkflowInfo(
        new PSWorkflowInfo(PSWorkflowInfo.TYPE_INCLUSIONARY, Arrays.asList(2, 7)));

    updaterWithDefault(7).resetDefaultWorkflow(editor);

    assertEquals(7, editor.getWorkflowId());
  }

  @Test
  public void testResetDefaultWorkflowFallsBackToFirstWhenConfiguredDefaultNotVisible() {
    PSContentEditor editor = new PSContentEditor("percNavTree", 315L, 4);
    editor.setWorkflowInfo(
        new PSWorkflowInfo(PSWorkflowInfo.TYPE_INCLUSIONARY, Arrays.asList(2, 7)));

    updaterWithDefault(6).resetDefaultWorkflow(editor);

    assertEquals(2, editor.getWorkflowId());
  }

  @Test
  public void testResetDefaultWorkflowFallsBackToFirstWhenConfiguredDefaultUnavailable() {
    PSContentEditor editor = new PSContentEditor("percNavTree", 315L, 4);
    editor.setWorkflowInfo(
        new PSWorkflowInfo(PSWorkflowInfo.TYPE_INCLUSIONARY, Arrays.asList(2, 7)));

    updaterWithDefault(null).resetDefaultWorkflow(editor);

    assertEquals(2, editor.getWorkflowId());
  }
}
