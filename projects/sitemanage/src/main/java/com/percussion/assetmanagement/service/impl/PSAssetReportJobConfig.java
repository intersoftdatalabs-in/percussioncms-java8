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
package com.percussion.assetmanagement.service.impl;

import java.io.Serializable;

/** Configuration for {@link PSAssetReportJob}. */
public class PSAssetReportJobConfig implements Serializable {

  private static final long serialVersionUID = 1L;

  private String reportType;

  private String toAddress;

  public PSAssetReportJobConfig() {}

  public PSAssetReportJobConfig(String reportType, String toAddress) {
    this.reportType = reportType;
    this.toAddress = toAddress;
  }

  public String getReportType() {
    return reportType;
  }

  public void setReportType(String reportType) {
    this.reportType = reportType;
  }

  public String getToAddress() {
    return toAddress;
  }

  public void setToAddress(String toAddress) {
    this.toAddress = toAddress;
  }
}
