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

import com.percussion.assetmanagement.data.PSFileAssetReportLine;
import com.percussion.assetmanagement.data.PSImageAssetReportLine;
import com.percussion.assetmanagement.service.IPSAssetService;
import com.percussion.error.PSExceptionUtils;
import com.percussion.share.async.impl.PSAsyncJob;
import com.percussion.workflow.PSWorkFlowUtils;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Async job that generates an asset CSV report and emails it. Status is queryable via {@code GET
 * /jobstatus/{jobId}} so the UI can show progress.
 */
public class PSAssetReportJob extends PSAsyncJob {

  private static final Logger log = LogManager.getLogger(PSAssetReportJob.class);

  public static final String ALL_FILES = "All Files";

  public static final String ALL_IMAGES = "All Images";

  public static final String NON_ADA_FILES = "Non ADA Complaint Files";

  public static final String NON_ADA_IMAGES = "Non ADA Complaint Images";

  private IPSAssetService assetService;

  private PSAssetReportJobConfig jobConfig;

  /**
   * Completed jobs are retained for polling, then discarded so they do not accumulate in the job
   * service map with their cloned request contexts.
   */
  private volatile long completedAtMillis = -1;

  /** Retention window for terminal job status, polled via {@code GET /jobstatus/{jobId}}. */
  private static final long COMPLETED_RETENTION_MILLIS = TimeUnit.MINUTES.toMillis(30);

  public IPSAssetService getAssetService() {
    return assetService;
  }

  public void setAssetService(IPSAssetService assetService) {
    this.assetService = assetService;
  }

  @Override
  protected void setCompleted() {
    completedAtMillis = System.currentTimeMillis();
    super.setCompleted();
  }

  /**
   * Discards completed jobs after the retention window (or once the result has been consumed, per
   * the base implementation) so polling works but memory does not grow indefinitely. Polling after
   * expiry reports success with an empty message, per {@code PSAsyncJobService} semantics for
   * unknown jobs.
   */
  @Override
  public boolean isDiscarded() {
    if (super.isDiscarded()) {
      return true;
    }
    if (!isCompleted() || completedAtMillis < 0) {
      return false;
    }
    return System.currentTimeMillis() - completedAtMillis > COMPLETED_RETENTION_MILLIS;
  }

  @Override
  protected void doInit(Object config) {
    if (!(config instanceof PSAssetReportJobConfig)) {
      throw new IllegalArgumentException("config must be PSAssetReportJobConfig");
    }
    this.jobConfig = (PSAssetReportJobConfig) config;
    setStatusMessage("Initializing " + jobConfig.getReportType() + " report");
  }

  @Override
  public void doRun() {
    String reportType = jobConfig.getReportType();
    String toAddress = jobConfig.getToAddress();
    try {
      setStatus(5);
      setStatusMessage("Running " + reportType + " report");
      List<String> report = buildReport(reportType);
      if (isCancelled()) {
        setStatusMessage("Report cancelled: " + reportType);
        setStatus(ABORT_STATUS);
        return;
      }
      setStatus(70);
      setStatusMessage("Sending " + reportType + " report email");
      sendReportMail(report, reportType, toAddress);
      setStatusMessage("Report emailed to " + toAddress);
      setStatus(COMPLETE_STATUS);
      setResult(toAddress);
    } catch (Exception e) {
      log.error("Error running asset report job: {}", PSExceptionUtils.getMessageForLog(e));
      log.debug(PSExceptionUtils.getDebugMessageForLog(e));
      try {
        sendFailureMail(reportType, toAddress, e);
      } catch (Exception mailEx) {
        log.error(
            "Error sending report failure notification: {}",
            PSExceptionUtils.getMessageForLog(mailEx));
        log.debug(PSExceptionUtils.getDebugMessageForLog(mailEx));
      }
      setStatusMessage("Report failed: " + e.getMessage());
      setStatus(ABORT_STATUS);
    } finally {
      setCompleted();
    }
  }

  private List<String> buildReport(String reportType) throws Exception {
    List<String> ret = new ArrayList<>();
    if (ALL_FILES.equals(reportType)) {
      List<PSFileAssetReportLine> files = assetService.findAllFileAssets();
      for (PSFileAssetReportLine row : files) {
        if (ret.isEmpty()) {
          ret.add(row.getHeaderRow());
        }
        String csv = row.toCSVRow();
        if (csv != null) {
          ret.add(csv);
        }
      }
    } else if (ALL_IMAGES.equals(reportType)) {
      List<PSImageAssetReportLine> images = assetService.findAllImageAssets();
      for (PSImageAssetReportLine row : images) {
        if (ret.isEmpty()) {
          ret.add(row.getHeaderRow());
        }
        String csv = row.toCSVRow();
        if (csv != null) {
          ret.add(csv);
        }
      }
    } else if (NON_ADA_FILES.equals(reportType)) {
      List<PSFileAssetReportLine> files = assetService.findNonCompliantFileAssets();
      for (PSFileAssetReportLine row : files) {
        if (ret.isEmpty()) {
          ret.add(row.getHeaderRow());
        }
        String csv = row.toCSVRow();
        if (csv != null) {
          ret.add(csv);
        }
      }
    } else if (NON_ADA_IMAGES.equals(reportType)) {
      List<PSImageAssetReportLine> images = assetService.findNonCompliantImageAssets();
      for (PSImageAssetReportLine row : images) {
        if (ret.isEmpty()) {
          ret.add(row.getHeaderRow());
        }
        String csv = row.toCSVRow();
        if (csv != null) {
          ret.add(csv);
        }
      }
    } else {
      throw new IllegalArgumentException("Unknown report type: " + reportType);
    }
    return ret;
  }

  private void sendReportMail(List<String> report, String reportType, String toAddress)
      throws Exception {
    String subject = "Report :" + reportType + " Generated";
    File tempFile = null;
    String body;
    if (report == null || report.isEmpty()) {
      body = "No Data found for report";
    } else {
      // Rows already end in CRLF via endRow(); write the UTF-8 BOM once and
      // append each row unchanged, mirroring PSCSVStreamingOutput.
      tempFile = Files.createTempFile("asset-report-", ".csv").toFile();
      try (FileOutputStream rawOut = new FileOutputStream(tempFile);
          OutputStreamWriter out = new OutputStreamWriter(rawOut, StandardCharsets.UTF_8)) {
        out.write("\uFEFF");
        for (String line : report) {
          out.write(line);
        }
        out.flush();
      } catch (IOException e) {
        log.error("Error writing report temp file: {}", PSExceptionUtils.getMessageForLog(e));
        throw e;
      }
      body = "Please find attached the Report";
    }
    PSWorkFlowUtils.sendMailWithAttachment(tempFile, subject, body, toAddress);
  }

  /**
   * Sends a failure notification so requesters who left the gadget still learn the report did not
   * run. Mirrors the legacy error path: same subject, error details plus a contact prompt, no
   * attachment.
   */
  private void sendFailureMail(String reportType, String toAddress, Exception cause)
      throws Exception {
    String subject = "Report :" + reportType + " Generated";
    StringBuilder body = new StringBuilder("Error occurred while generating ");
    body.append(reportType).append(" report");
    if (cause != null && cause.getMessage() != null) {
      body.append(": ").append(cause.getMessage());
    }
    body.append("\nPlease contact System Administrator");
    PSWorkFlowUtils.sendMailWithAttachment(null, subject, body.toString(), toAddress);
  }
}
