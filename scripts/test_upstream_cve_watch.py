#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Offline unit tests for scripts/upstream-cve-watch.py."""

from __future__ import annotations

import importlib.util
import json
from pathlib import Path
import sys
import tempfile
import unittest

SCRIPT_PATH = Path(__file__).resolve().parent / "upstream-cve-watch.py"
SPEC = importlib.util.spec_from_file_location("upstream_cve_watch", SCRIPT_PATH)
assert SPEC is not None and SPEC.loader is not None
watch = importlib.util.module_from_spec(SPEC)
sys.modules["upstream_cve_watch"] = watch
SPEC.loader.exec_module(watch)


def _json_resp(status: int, payload: object) -> watch.HttpResponse:
    return watch.HttpResponse(status=status, body=json.dumps(payload).encode("utf-8"))


class UpstreamCveWatchTests(unittest.TestCase):
    def test_solr_paging_and_repo1_fallback(self) -> None:
        fork = {
            "id": "demo-fork",
            "upstream_base_version": "1.2.3",
            "upstream_groups": ["org.example"],
            "upstream_gavs": ["org.example:extra-lib"],
        }

        # Case 1: Solr returns 2 pages
        def solr_paged(method, url, data, headers, timeout):
            if method == "GET" and "raw.githubusercontent.com" in url:
                return watch.HttpResponse(404, b"")
            if method == "GET" and "search.maven.org" in url:
                if "start=0" in url:
                    return _json_resp(
                        200,
                        {
                            "response": {
                                "numFound": 3,
                                "docs": [{"a": "mod-a"}, {"a": "mod-b"}],
                            }
                        },
                    )
                if "start=2" in url:
                    return _json_resp(
                        200, {"response": {"numFound": 3, "docs": [{"a": "mod-c"}]}}
                    )
            if method == "HEAD" and "mod-a-1.2.3.pom" in url:
                return watch.HttpResponse(200, b"")
            if method == "HEAD" and "mod-b-1.2.3.pom" in url:
                return watch.HttpResponse(404, b"")
            if method == "HEAD" and "mod-c-1.2.3.pom" in url:
                return watch.HttpResponse(200, b"")
            raise AssertionError(f"Unexpected request: {method} {url}")

        gavs = watch.enumerate_fork_gavs(fork, http_request=solr_paged)
        self.assertEqual(
            gavs,
            ["org.example:extra-lib", "org.example:mod-a", "org.example:mod-c"],
        )

        # Case 2: Solr fails -> fallback to repo1 directory HTML
        def solr_fail_repo1_ok(method, url, data, headers, timeout):
            if method == "GET" and "raw.githubusercontent.com" in url:
                return watch.HttpResponse(404, b"")
            if method == "GET" and "search.maven.org" in url:
                raise TimeoutError("solr timed out")
            if method == "GET" and url == "https://repo1.maven.org/maven2/org/example/":
                html = (
                    '<a href="../">../</a>'
                    '<a href="mod-a/">mod-a/</a>'
                    '<a href="mod-d/">mod-d/</a>'
                )
                return watch.HttpResponse(200, html.encode("utf-8"))
            if method == "HEAD" and "mod-a-1.2.3.pom" in url:
                return watch.HttpResponse(200, b"")
            if method == "HEAD" and "mod-d-1.2.3.pom" in url:
                return watch.HttpResponse(200, b"")
            raise AssertionError(f"Unexpected request: {method} {url}")

        gavs_fb = watch.enumerate_fork_gavs(fork, http_request=solr_fail_repo1_ok)
        self.assertEqual(
            gavs_fb,
            ["org.example:extra-lib", "org.example:mod-a", "org.example:mod-d"],
        )

    def test_prefix_and_exclude_filters(self) -> None:
        fork = {
            "id": "spring-test",
            "upstream_base_version": "5.3.39",
            "upstream_groups": ["org.springframework"],
            "include_artifact_prefixes": ["spring-"],
            "exclude_artifacts": ["spring-r2dbc", "org.springframework:spring-jcl"],
            "upstream_gavs": ["org.springframework:spring-core"],
        }
        checked_heads = []

        def http_fn(method, url, data, headers, timeout):
            if method == "GET" and "raw.githubusercontent.com" in url:
                return watch.HttpResponse(404, b"")
            if method == "GET" and "search.maven.org" in url:
                return _json_resp(
                    200,
                    {
                        "response": {
                            "numFound": 5,
                            "docs": [
                                {"a": "spring-webflux"},
                                {"a": "spring-r2dbc"},
                                {"a": "spring-jcl"},
                                {"a": "other-project"},
                            ],
                        }
                    },
                )
            if method == "HEAD":
                checked_heads.append(url)
                return watch.HttpResponse(200, b"")
            raise AssertionError(f"Unexpected request: {method} {url}")

        gavs = watch.enumerate_fork_gavs(fork, http_request=http_fn)
        self.assertEqual(
            gavs,
            ["org.springframework:spring-core", "org.springframework:spring-webflux"],
        )
        self.assertEqual(len(checked_heads), 1)
        self.assertIn("spring-webflux-5.3.39.pom", checked_heads[0])

    def test_osv_chunking_and_next_page_token(self) -> None:
        # 505 queries -> 2 chunks (500 + 5), with query #1 having a next_page_token
        queries = [
            {"version": "1.0", "package": {"ecosystem": "Maven", "name": f"g:a{i}"}}
            for i in range(505)
        ]
        batch_calls = []

        def http_fn(method, url, data, headers, timeout):
            self.assertEqual(method, "POST")
            self.assertEqual(url, watch.OSV_QUERYBATCH_URL)
            req_body = json.loads(data.decode("utf-8"))
            qlist = req_body["queries"]
            batch_calls.append(len(qlist))
            results = []
            for q in qlist:
                name = q["package"]["name"]
                if name == "g:a1" and "page_token" not in q:
                    results.append(
                        {"vulns": [{"id": "GHSA-1"}], "next_page_token": "tok2"}
                    )
                elif name == "g:a1" and q.get("page_token") == "tok2":
                    results.append({"vulns": [{"id": "GHSA-2"}]})
                elif name == "g:a504":
                    results.append({"vulns": [{"id": "GHSA-504"}]})
                else:
                    results.append({})
            return _json_resp(200, {"results": results})

        res = watch.query_osv_batch(queries, http_request=http_fn)
        self.assertEqual(batch_calls, [500, 1, 5])
        self.assertEqual([v["id"] for v in res[1]], ["GHSA-1", "GHSA-2"])
        self.assertEqual([v["id"] for v in res[504]], ["GHSA-504"])
        self.assertEqual(res[0], [])

    def test_patched_cves_alias_filtering(self) -> None:
        fork = {
            "id": "tika-2.9",
            "fork_repo": "https://github.com/intersoftdatalabs-in/tika",
            "branch": "intersoft/2.9.x",
            "release_tag": "v2.9.4.1",
            "intersoft_group_id": "com.intsof.lts.tika",
            "intersoft_version": "2.9.4.1",
            "upstream_base_version": "2.9.4",
            "upstream_groups": ["org.apache.tika"],
            "upstream_gavs": ["org.apache.tika:tika-core"],
            "patched_cves": ["CVE-2025-54988"],
        }

        def http_fn(method, url, data, headers, timeout):
            if method == "GET" and "raw.githubusercontent.com" in url:
                return watch.HttpResponse(404, b"")
            if method == "GET" and "search.maven.org" in url:
                return _json_resp(
                    200,
                    {"response": {"numFound": 1, "docs": [{"a": "tika-core"}]}},
                )
            if method == "HEAD":
                return watch.HttpResponse(200, b"")
            if method == "POST" and url == watch.OSV_QUERYBATCH_URL:
                return _json_resp(
                    200,
                    {
                        "results": [
                            {
                                "vulns": [
                                    {"id": "GHSA-patched"},
                                    {"id": "GHSA-unpatched"},
                                ]
                            }
                        ]
                    },
                )
            if method == "GET" and url.endswith("/GHSA-patched"):
                return _json_resp(
                    200,
                    {
                        "id": "GHSA-patched",
                        "aliases": ["CVE-2025-54988"],
                        "summary": "Patched XXE",
                    },
                )
            if method == "GET" and url.endswith("/GHSA-unpatched"):
                return _json_resp(
                    200,
                    {
                        "id": "GHSA-unpatched",
                        "aliases": ["CVE-2026-99999"],
                        "summary": "Unpatched bug",
                    },
                )
            raise AssertionError(f"Unexpected request: {method} {url}")

        cov = watch.analyze_fork(fork, http_request=http_fn)
        self.assertEqual(cov.status, "ok")
        self.assertEqual(cov.artifacts_checked, 1)
        self.assertEqual(cov.advisories_found, 2)
        self.assertEqual(cov.unpatched_count, 1)
        self.assertEqual(cov.findings[0].primary_id, "CVE-2026-99999")
        self.assertEqual(cov.findings[0].vuln_id, "GHSA-unpatched")

    def test_fail_loudly_on_zero_artifacts_or_osv_error(self) -> None:
        manifest = {
            "schema_version": 2,
            "forks": [
                {
                    "id": "empty-fork",
                    "fork_repo": "https://github.com/intersoftdatalabs-in/empty",
                    "branch": "main",
                    "release_tag": "v1",
                    "intersoft_group_id": "com.intsof",
                    "intersoft_version": "1.0.1",
                    "upstream_base_version": "1.0.0",
                    "upstream_groups": ["org.empty"],
                    "upstream_gavs": [],
                    "patched_cves": [],
                }
            ],
        }

        def http_fn(method, url, data, headers, timeout):
            if method == "GET" and "raw.githubusercontent.com" in url:
                return watch.HttpResponse(404, b"")
            if method == "GET" and "search.maven.org" in url:
                return _json_resp(200, {"response": {"numFound": 0, "docs": []}})
            if method == "GET" and "repo1.maven.org" in url:
                return watch.HttpResponse(200, b"<html></html>")
            raise AssertionError(f"Unexpected request: {method} {url}")

        gh_calls = []
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            mpath = tmp_path / "manifest.json"
            spath = tmp_path / "summary.md"
            mpath.write_text(json.dumps(manifest), encoding="utf-8")

            rc = watch.run_watch(
                manifest_path=str(mpath),
                repo="intersoftdatalabs-in/percussioncms-java8",
                dry_run=False,
                max_new=60,
                step_summary_path=str(spath),
                retire_issue_number=510,
                http_request=http_fn,
                gh_runner=lambda args: gh_calls.append(args) or "",
            )
            self.assertEqual(rc, 1)
            self.assertEqual(gh_calls, [])
            summary_text = spath.read_text(encoding="utf-8")
            self.assertIn("empty-fork", summary_text)
            self.assertIn("ERROR:", summary_text)

    def test_issue_dedupe_cap_dry_run_and_retire_510(self) -> None:
        fork = {
            "id": "spring-framework-5.3",
            "fork_repo": "https://github.com/intersoftdatalabs-in/spring-framework",
            "branch": "intersoft/5.3.x",
            "release_tag": "v5.3.39.1",
            "intersoft_group_id": "com.intsof.lts.springframework",
            "intersoft_version": "5.3.39.1",
            "upstream_base_version": "5.3.39",
            "patched_cves": [],
        }
        findings = [
            watch.AdvisoryFinding(
                fork=fork,
                vuln_id="GHSA-closed-dup",
                primary_id="CVE-2026-1111",
                aliases=["CVE-2026-1111", "GHSA-closed-dup"],
                gavs=["org.springframework:spring-web"],
                summary="Already closed",
            ),
            watch.AdvisoryFinding(
                fork=fork,
                vuln_id="GHSA-search-lag-dup",
                primary_id="CVE-2026-2222",
                aliases=["CVE-2026-2222", "GHSA-search-lag-dup"],
                gavs=["org.springframework:spring-webflux"],
                summary="Found only via search",
            ),
            watch.AdvisoryFinding(
                fork=fork,
                vuln_id="GHSA-new-1",
                primary_id="CVE-2026-3333",
                aliases=["CVE-2026-3333", "GHSA-new-1"],
                gavs=["org.springframework:spring-websocket"],
                summary="New issue 1",
            ),
            watch.AdvisoryFinding(
                fork=fork,
                vuln_id="GHSA-new-2",
                primary_id="CVE-2026-4444",
                aliases=["CVE-2026-4444", "GHSA-new-2"],
                gavs=["org.springframework:spring-core"],
                summary="Capped issue 2",
            ),
        ]

        recorded = []

        def fake_gh(args):
            recorded.append(args)
            if args[:2] == ["label", "create"]:
                return ""
            if args[:2] == ["issue", "list"] and "--label" in args:
                return json.dumps(
                    [
                        {
                            "number": 600,
                            "title": "old closed",
                            "state": "CLOSED",
                            "body": "<!-- cve-watch:GHSA-closed-dup:spring-framework-5.3 -->",
                        }
                    ]
                )
            if args[:2] == ["issue", "list"] and "--search" in args:
                token = args[args.index("--search") + 1]
                if "GHSA-search-lag-dup" in token:
                    return json.dumps(
                        [
                            {
                                "number": 601,
                                "title": "other",
                                "state": "CLOSED",
                                "body": "<!-- cve-watch:GHSA-search-lag-dup:spring-framework-5.3 -->",
                            }
                        ]
                    )
                return json.dumps([])
            if args[:2] == ["issue", "create"]:
                return "https://github.com/intersoftdatalabs-in/percussioncms-java8/issues/700\n"
            if args[:3] == ["issue", "view", "510"]:
                return json.dumps({"state": "OPEN"})
            if args[:2] in (["issue", "comment"], ["issue", "close"]):
                return ""
            raise AssertionError(f"Unexpected gh call: {args}")

        created, skipped, capped = watch.file_per_advisory_issues(
            repo="intersoftdatalabs-in/percussioncms-java8",
            findings=findings,
            max_new=1,
            gh_runner=fake_gh,
        )
        self.assertEqual(
            created,
            ["https://github.com/intersoftdatalabs-in/percussioncms-java8/issues/700"],
        )
        self.assertEqual(skipped, 2)
        self.assertEqual(capped, 1)

        retired = watch.retire_legacy_issue(
            repo="intersoftdatalabs-in/percussioncms-java8",
            issue_number=510,
            created_urls=created,
            gh_runner=fake_gh,
        )
        self.assertTrue(retired)
        self.assertTrue(any(a[:3] == ["issue", "close", "510"] for a in recorded))
        self.assertTrue(any("--reason" in a and "completed" in a for a in recorded))

        # Already closed #510 -> no comment/close
        retired_again = watch.retire_legacy_issue(
            repo="intersoftdatalabs-in/percussioncms-java8",
            issue_number=510,
            created_urls=[],
            gh_runner=lambda args: json.dumps({"state": "CLOSED"}),
        )
        self.assertFalse(retired_again)

    def test_intersoft_tracker_filtering_and_scope_labels(self) -> None:
        fork = {
            "id": "spring-framework-5.3",
            "fork_repo": "https://github.com/intersoftdatalabs-in/spring-framework",
            "branch": "intersoft/5.3.x",
            "release_tag": "v5.3.39.1",
            "intersoft_group_id": "com.intsof.lts.springframework",
            "intersoft_version": "5.3.39.1",
            "upstream_base_version": "5.3.39",
            "upstream_groups": ["org.springframework"],
            "upstream_gavs": ["org.springframework:spring-web"],
            "patched_cves": [],
        }

        tracker_doc = {
            "schema_version": 1,
            "fork_id": "spring-framework-5.3",
            "upstream_base_version": "5.3.39",
            "entries": [
                {
                    "cve": "CVE-2026-0001",
                    "osv_id": "GHSA-patched-1",
                    "severity": "high",
                    "status": "patched",
                    "downstream_projects": [],
                },
                {
                    "cve": "CVE-2026-0002",
                    "osv_id": "GHSA-notreq-1",
                    "severity": "critical",
                    "status": "not_required",
                    "downstream_projects": [
                        {
                            "project_id": "percussioncms-java8",
                            "required": False,
                            "rationale": "not used",
                        }
                    ],
                },
                {
                    "cve": "CVE-2026-0003",
                    "osv_id": "GHSA-pend-1",
                    "severity": "medium",
                    "status": "pending",
                    "downstream_projects": [
                        {
                            "project_id": "percussioncms-java8",
                            "required": True,
                            "rationale": "actively used",
                        }
                    ],
                },
            ],
        }
        downstream_doc = {
            "schema_version": 1,
            "fork_id": "spring-framework-5.3",
            "projects": [
                {
                    "id": "percussioncms-java8",
                    "repo": "https://github.com/intersoftdatalabs-in/percussioncms-java8",
                    "default_branch": "main",
                    "active": True,
                    "consumed_artifacts": ["spring-web"],
                }
            ],
        }

        def http_fn(method, url, data, headers, timeout):
            if method == "GET" and url.endswith("/.intersoft/upstream-cve-tracker.json"):
                return _json_resp(200, tracker_doc)
            if method == "GET" and url.endswith("/.intersoft/supported-downstream-projects.json"):
                return _json_resp(200, downstream_doc)
            if method == "GET" and "search.maven.org" in url:
                return _json_resp(
                    200,
                    {
                        "response": {
                            "numFound": 2,
                            "docs": [{"a": "spring-web"}, {"a": "spring-webflux"}],
                        }
                    },
                )
            if method == "HEAD":
                return watch.HttpResponse(200, b"")
            if method == "POST" and url == watch.OSV_QUERYBATCH_URL:
                return _json_resp(
                    200,
                    {
                        "results": [
                            {"vulns": [{"id": "GHSA-patched-1"}, {"id": "GHSA-pend-1"}]},
                            {"vulns": [{"id": "GHSA-notreq-1"}, {"id": "GHSA-new-flux"}]},
                        ]
                    },
                )
            details_map = {
                "GHSA-patched-1": {
                    "id": "GHSA-patched-1",
                    "aliases": ["CVE-2026-0001"],
                    "database_specific": {"severity": "HIGH"},
                    "summary": "Patched",
                },
                "GHSA-notreq-1": {
                    "id": "GHSA-notreq-1",
                    "aliases": ["CVE-2026-0002"],
                    "database_specific": {"severity": "CRITICAL"},
                    "summary": "Not required",
                },
                "GHSA-pend-1": {
                    "id": "GHSA-pend-1",
                    "aliases": ["CVE-2026-0003"],
                    "database_specific": {"severity": "MODERATE"},
                    "summary": "Pending in spring-web",
                },
                "GHSA-new-flux": {
                    "id": "GHSA-new-flux",
                    "aliases": ["CVE-2026-0004"],
                    "database_specific": {"severity": "CRITICAL"},
                    "summary": "New in spring-webflux",
                },
            }
            for k, v in details_map.items():
                if method == "GET" and url.endswith(f"/{k}"):
                    return _json_resp(200, v)
            raise AssertionError(f"Unexpected request: {method} {url}")

        cov = watch.analyze_fork(fork, http_request=http_fn)
        self.assertEqual(cov.status, "ok")
        self.assertEqual(cov.unpatched_count, 2)
        by_cve = {f.primary_id: f for f in cov.findings}
        self.assertEqual(set(by_cve.keys()), {"CVE-2026-0003", "CVE-2026-0004"})
        self.assertEqual(by_cve["CVE-2026-0003"].severity, "medium")
        self.assertTrue(by_cve["CVE-2026-0003"].affects_project)
        self.assertIn("affects:percussioncms", by_cve["CVE-2026-0003"].labels)
        self.assertIn("severity:medium", by_cve["CVE-2026-0003"].labels)

        self.assertEqual(by_cve["CVE-2026-0004"].severity, "critical")
        self.assertFalse(by_cve["CVE-2026-0004"].affects_project)
        self.assertIn("scope:fork-only", by_cve["CVE-2026-0004"].labels)
        self.assertIn("severity:critical", by_cve["CVE-2026-0004"].labels)

    def test_extract_severity_normalization(self) -> None:
        self.assertEqual(watch._extract_severity({"database_specific": {"severity": "CRITICAL"}}), "critical")
        self.assertEqual(watch._extract_severity({"database_specific": {"severity": "HIGH"}}), "high")
        self.assertEqual(watch._extract_severity({"database_specific": {"severity": "MODERATE"}}), "medium")
        self.assertEqual(watch._extract_severity({"database_specific": {"severity": "MEDIUM"}}), "medium")
        self.assertEqual(watch._extract_severity({"database_specific": {"severity": "LOW"}}), "low")
        self.assertEqual(watch._extract_severity({}), "unknown")

    def test_file_per_advisory_issues_applies_severity_and_scope_labels(self) -> None:
        fork = {
            "id": "spring-framework-5.3",
            "fork_repo": "https://github.com/intersoftdatalabs-in/spring-framework",
            "branch": "intersoft/5.3.x",
            "release_tag": "v5.3.39.1",
            "intersoft_group_id": "com.intsof.lts.springframework",
            "intersoft_version": "5.3.39.1",
            "upstream_base_version": "5.3.39",
        }
        finding = watch.AdvisoryFinding(
            fork=fork,
            vuln_id="GHSA-1",
            primary_id="CVE-2026-9001",
            aliases=["CVE-2026-9001", "GHSA-1"],
            gavs=["org.springframework:spring-web"],
            summary="Test issue",
            severity="high",
            affects_project=True,
        )
        create_calls = []

        def fake_gh(args):
            if args[:2] == ["label", "create"]:
                return ""
            if args[:2] == ["issue", "list"]:
                return "[]"
            if args[:2] == ["issue", "create"]:
                create_calls.append(args)
                return "https://github.com/intersoftdatalabs-in/percussioncms-java8/issues/701\n"
            raise AssertionError(f"Unexpected gh call: {args}")

        created, skipped, capped = watch.file_per_advisory_issues(
            repo="intersoftdatalabs-in/percussioncms-java8",
            findings=[finding],
            max_new=10,
            gh_runner=fake_gh,
        )
        self.assertEqual(len(created), 1)
        self.assertEqual(skipped, 0)
        self.assertEqual(capped, 0)
        label_arg = create_calls[0][create_calls[0].index("--label") + 1]
        self.assertEqual(
            label_arg,
            "security,dependencies,cve-watch,severity:high,affects:percussioncms",
        )


if __name__ == "__main__":
    unittest.main()
