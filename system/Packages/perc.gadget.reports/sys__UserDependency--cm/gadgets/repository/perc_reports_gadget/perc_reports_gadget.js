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

var PercServiceUtils = percJQuery.PercServiceUtils;
var currentReportType;
var currentReportEndpoint;

$(document).ready(function() {
    displayAvailableReports();
    bindReportEvents();
    gadgets.window.setTitle(I18N.message("perc.ui.reports.gadget@Reports"));
});

function displayAvailableReports() {

    const percReportHelp = I18N.message("perc.ui.reports.gadget@Report Help");
    
    $('.perc-report-help-text').text(percReportHelp);

    const percReportsList = [
        {type: I18N.message("perc.ui.reports.gadget@All Files"), endpoint: 'all-files'},
        {type: I18N.message("perc.ui.reports.gadget@All Images"), endpoint: 'all-images'},
        {type: I18N.message("perc.ui.reports.gadget@Non-ADA Compliant Files"), endpoint: 'non-ada-compliant-files'},
        {type: I18N.message("perc.ui.reports.gadget@Non-ADA Compliant Images"), endpoint: 'non-ada-compliant-images'}
    ];
    var reportListHtml = '';
    $(percReportsList).each(function(index, report) {
        reportListHtml +=  `<div class="perc-report-row">
                          <div class="perc-generate-report-container"><button class="perc-generate-report btn btn-primary" title="${report.type}" data-perc-report-type="${report.type}" data-perc-report-endpoint="${report.endpoint}">${report.type}</button></div>
                        </div>`;
    });
    $('#percReportGadgetTarget').html(reportListHtml);
}

function bindReportEvents() {
    $('.perc-generate-report').off('click.percReport').on('click.percReport', function() {
        // Prevent double-submit while a report request is in flight
        if ($(this).prop('disabled')) {
            return;
        }
        processReport(this);
    });
}

function setReportsBusy(busy, activeButton) {
    var buttons = $('.perc-generate-report');
    if (busy) {
        buttons.prop('disabled', true).addClass('perc-report-disabled').attr('aria-disabled', 'true');
        if (activeButton) {
            $(activeButton).addClass('perc-report-active');
        }
        $('#percReportGadgetTarget').attr('aria-busy', 'true');
    } else {
        buttons.prop('disabled', false).removeClass('perc-report-disabled perc-report-active').removeAttr('aria-disabled');
        $('#percReportGadgetTarget').removeAttr('aria-busy');
    }
}

function processReport(eventObject) {
    //It opens dialog if email is empty
    percJQuery.perc_ChangeUserEmailDialog.openDialogIfEmptyEmail();
    currentReportType = $(eventObject).data('perc-report-type');
    currentReportEndpoint = $(eventObject).data('perc-report-endpoint');
    setReportsBusy(true, eventObject);
    path = constructPath(currentReportEndpoint);
    requestReport(path);
}

function constructPath(endpoint) {
    path = `/rest/assets/reports/${endpoint}`;
    return path;
}

function requestReport(path) {
    // 9th arg is abortCallback: makeRequest only invokes it (not the normal
    // callback) on network abort / XHR status 0. Without it buttons stay disabled.
    PercServiceUtils.makeRequest(path, 'GET', false, requestReportCallback, null, null, null, null, requestReportAborted);
}

function requestReportAborted() {
    // Route aborts through the error path so buttons re-enable and user can retry.
    requestReportCallback('error', {aborted: true});
}

function requestReportCallback(status, result) {
    setReportsBusy(false);
    // Keep modal titles short: alert_dialog sizes width as title.length * 35,
    // so the full-sentence Report Problem string (~1400px) overflows small viewports.
    var modalTitle = I18N.message("perc.ui.reports.gadget@Reports");
    if (status == 'error') {
        var errMsg = I18N.message("perc.ui.reports.gadget@Report Problem")+`'${currentReportType}'`;
        showReportAlert(errMsg, false);
        showReportModal(modalTitle, errMsg, false);
    }
    else {
        var jobId = extractJobId(result);
        // Capture per-job so a second report started while polling does not relabel this one.
        var reportType = currentReportType;
        if (jobId) {
            var startedMsg = I18N.message("perc.ui.reports.gadget@Report Successful")+`'${reportType}'`;
            showReportAlert(startedMsg + ' (job #' + jobId + ')', true);
            pollReportJob(jobId, reportType, 0, 0);
        } else {
            // Old server without jobId: keep previous immediate confirmation.
            var okMsg = I18N.message("perc.ui.reports.gadget@Report Successful")+`'${reportType}'`;
            showReportAlert(okMsg, true);
            showReportModal(modalTitle, okMsg, true);
        }
    }
}

function parseJsonData(data) {
    if (typeof data === 'string') {
        try {
            return JSON.parse(data);
        } catch (e) {
            return null;
        }
    }
    return data;
}

function extractJobId(result) {
    if (!result) {
        return null;
    }
    var data = parseJsonData(result.data);
    if (!data) {
        return null;
    }
    // REST server wraps root values: {"AssetReportJobResponse": {"jobId": N}}.
    if (data.AssetReportJobResponse) {
        data = data.AssetReportJobResponse;
    }
    var id = data.jobId;
    if (id === undefined || id === null) {
        id = data.jobid;
    }
    if (id === undefined || id === null) {
        id = data.Long;
    }
    if (id === undefined || id === null || id === '' || id === 0 || id === '0') {
        return null;
    }
    return id;
}

function extractJobStatus(result) {
    if (!result) {
        return null;
    }
    var data = parseJsonData(result.data);
    if (!data) {
        return null;
    }
    // GET /jobstatus/{jobId} wraps fields: {"asyncJobStatus": {status, message, jobId}}.
    if (data.asyncJobStatus) {
        data = data.asyncJobStatus;
    }
    return data;
}

function reportJobStatusUrl(jobId) {
    try {
        var paths = (typeof percJQuery !== 'undefined' && percJQuery.perc_paths) ? percJQuery.perc_paths : null;
        if (paths && paths.JOB_STATUS) {
            return paths.JOB_STATUS + '/' + jobId;
        }
    } catch (e) {
        // fall through to default
    }
    return '/Rhythmyx/services/share/jobstatus/' + jobId;
}

function pollReportJob(jobId, reportType, attempt, consecutiveErrors) {
    var maxAttempts = 200;
    var maxConsecutiveErrors = 3;
    if (attempt > maxAttempts) {
        // Polling budget spent: say so explicitly so this is not mistaken for a failed report.
        // The job may still complete and email the report afterwards.
        var timeoutTitle = I18N.message("perc.ui.reports.gadget@Reports");
        var timeoutMsg = I18N.message("perc.ui.reports.gadget@Report Tracking Timed Out")+`'${reportType}' (job #${jobId})`;
        showReportAlert(timeoutMsg, false);
        showReportModal(timeoutTitle, timeoutMsg, false);
        return;
    }
    var onPollError = function() {
        var errors = (consecutiveErrors || 0) + 1;
        if (errors >= maxConsecutiveErrors) {
            var modalTitle = I18N.message("perc.ui.reports.gadget@Reports");
            var errMsg = I18N.message("perc.ui.reports.gadget@Report Problem")+`'${reportType}'`;
            showReportAlert(errMsg, false);
            showReportModal(modalTitle, errMsg, false);
            return;
        }
        setTimeout(function() { pollReportJob(jobId, reportType, attempt + 1, errors); }, 3000);
    };
    PercServiceUtils.makeRequest(reportJobStatusUrl(jobId), 'GET', false, function(status, result) {
        var modalTitle = I18N.message("perc.ui.reports.gadget@Reports");
        if (status == 'error') {
            onPollError();
            return;
        }
        var data = extractJobStatus(result);
        if (!data) {
            onPollError();
            return;
        }
        var jobStatus = data.status;
        var jobMessage = data.message || '';
        if (jobStatus === 100) {
            var doneMsg = I18N.message("perc.ui.reports.gadget@Report Successful")+`'${reportType}'`;
            showReportAlert(doneMsg, true);
            showReportModal(modalTitle, jobMessage || doneMsg, true);
        } else if (jobStatus === -1) {
            var errMsg = I18N.message("perc.ui.reports.gadget@Report Problem")+`'${reportType}'`;
            showReportAlert(jobMessage || errMsg, false);
            showReportModal(modalTitle, jobMessage || errMsg, false);
        } else {
            var progress = (jobStatus !== undefined && jobStatus !== null) ? ' (' + jobStatus + '%)' : '';
            var runningMsg = I18N.message("perc.ui.reports.gadget@Report Successful")+`'${reportType}'` + progress;
            showReportAlert(runningMsg, true);
            setTimeout(function() { pollReportJob(jobId, reportType, attempt + 1, 0); }, 3000);
        }
    }, null, null, null, null, onPollError);
}

function saveData(data) {
    fileDate = createFileDate();
    fileName = `percussion-report-${currentReportEndpoint}-${fileDate}.csv`;
    const a = document.createElement("a");
    document.body.appendChild(a);
    a.style = "display: none";

    const blob = new Blob([data.data], {type: "octet/stream"}),
        url = window.URL.createObjectURL(blob);
    a.href = url;
    a.download = fileName;
    a.click();
    window.URL.revokeObjectURL(url);

}

function showReportAlert(message, isSuccess) {
    var target = $('#percReportAlertTarget');
    target.stop(true, true);
    target.removeClass('perc-report-success perc-report-error');
    target.addClass(isSuccess ? 'perc-report-success' : 'perc-report-error');
    target.attr('role', 'status').attr('aria-live', 'polite');
    target.fadeOut('fast', function() {
        target.text(message);
        target.fadeIn('fast');
    });
}

function showReportModal(title, message, isSuccess) {
    try {
        var utils = (typeof percJQuery !== 'undefined' && percJQuery.perc_utils) ? percJQuery.perc_utils : null;
        if (utils && typeof utils.alert_dialog === 'function') {
            utils.alert_dialog({
                title: title,
                content: $('<div/>').addClass(isSuccess ? 'perc-report-modal-success' : 'perc-report-modal-error').text(message)
            });
            return;
        }
        var dlg = $('#percReportModalTarget');
        if (!dlg.length) {
            dlg = $('<div id="percReportModalTarget" role="alertdialog" aria-modal="true"></div>').appendTo('body');
        }
        dlg.text(message);
        if (typeof dlg.perc_dialog === 'function') {
            dlg.perc_dialog({
                title: title,
                modal: true,
                resizable: false,
                percButtons: {
                    'Ok': {
                        click: function() { dlg.dialog('close'); },
                        id: 'perc-report-modal-ok'
                    }
                }
            });
        } else if (typeof dlg.dialog === 'function') {
            dlg.dialog({title: title, modal: true, buttons: {Ok: function() { $(this).dialog('close'); }}});
        }
    } catch (e) {
        // Inline alert above remains as fallback
    }
}

function createFileDate() {
    var newDate = new Date();
    return (new Date()).toISOString().split('T')[0]+'-'+newDate.getTime();
}
