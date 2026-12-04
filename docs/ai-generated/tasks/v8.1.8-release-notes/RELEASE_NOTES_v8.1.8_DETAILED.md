# Release Notes for v8.1.8 (Detailed)

## Overview

PercussionCMS **v8.1.8** is a major security, database-compatibility, and stability release on the Java 8 (`JDK 1.8.0`) maintenance line. It combines:

- **Comprehensive Java 8 LTS Security & CVE Remediation (98 CVEs newly addressed):** Backports across 8 Intersoft Java 8 LTS dependency forks (`com.intsof.lts.*` and `org.apache.derby:10.14.2.1`), retirement of EOL/insecure libraries (Apache SOAP, Commons HttpClient 3.1, OWASP ESAPI, Spring LDAP / `perc-secure-membership`, Jasypt, Jackrabbit JCR Commons, AntiSamy, `json-lib`, `jettison`, `rhino`, `jtds`, `javafaker`), proactive runtime hardening (`CVE-2026-114938` Base64 intrinsic mitigation, `T2.1`–`T2.20`, TLS weak-cipher removal), and broad CodeQL static analysis remediation.
- **MySQL 8 Support (CMS & DTS):** Ships MySQL Connector/J `8.4.0` (and MariaDB Connector/J `3.5.11` for DTS), purges legacy MySQL 5.1.x connectors on install/upgrade, and rewrites legacy `com.mysql.jdbc.Driver` datasource references.
- **UI, Reporting & Widget Stability:** Asynchronous asset reports with job status polling, Reports gadget UX safety improvements, EC2 IMDSv2 support, responsive theme decoration grid fixes, and dozens of widget/DTS/WebUI bug fixes backed by an expanded Playwright QA suite.

**Base Tag:** `v8.1.7`  
**Target Branch:** `main` (`8.1.8-SNAPSHOT`, 235 first-parent commits since tag `v8.1.7` / 258 from `bc6048110..9789b45e1`)  
**Java Compatibility:** Strictly **JDK 1.8.0** (`javax.*` namespace, bytecode level `<= 52`).

*(Note on PR references: Commits `#1158`–`#1173` immediately following `v8.1.7` originate from the prior `percussion/percussioncms` repository; PRs `#8`–`#509` are in `intersoftdatalabs-in/percussioncms-java8`.)*

---

## Highlights & Improvements

### 1. MySQL 8 Authentication & Driver Modernization (`#5` / `#39`, `#273`–`#276`)

Installations upgraded from earlier 8.1.x releases could retain legacy MySQL Connector/J 5.1.x JARs on the classpath, causing MySQL 8 connection pools to fail with `Client does not support authentication protocol requested by server`.

- **Shipped Drivers:** v8.1.8 ships **MySQL Connector/J 8.4.0** for both CMS and DTS, and **MariaDB Connector/J 3.5.11** for DTS. Both run on Java 8 and support MySQL 8's default `caching_sha2_password` plugin without database-side workarounds.
- **Automatic Legacy Purge on Install/Upgrade:** CMS and DTS installers delete all `mysql-connector*.jar` and `mm.mysql*.jar` files from managed JDBC directories (`Deployment/Server/common/lib`, `lib`, `lib/jdbc`, `perc-lib`, `perc-lib/jdbc` on DTS; `jetty/base/lib/jdbc` on CMS) and log each removal (`Deleting <path>`).
- **Datasource Migration:** Upgrades automatically rewrite `com.mysql.jdbc.Driver` to `com.mysql.cj.jdbc.Driver` in `perc-datasources.{properties,xml}` (DTS) and `perc-ds.{properties,xml}`, `rxconfig/Server/config.xml`, and `rxconfig/Installer/rxrepository.properties` (CMS).
- **CI Regression Guards:** `scripts/check-legacy-mysql-connector.py` and `scripts/test-mysql-connector-upgrade.py` (`#282`) run on every PR.

### 2. Asset Reports Async Execution & Gadget UX (`#488`, `#485`, `#482`)

- **Async Asset Reports (`#488`):** Asset reports now execute as background async jobs with `jobstatus` polling, preventing long-running report generation from timing out HTTP requests.
- **Reports Gadget Safety (`#485`):** Report action buttons disable immediately on click and display a modal confirmation, preventing duplicate report runs.
- **Report-Mail SMTP Diagnostics (`#482`):** Improved diagnostics for report-mail SMTP failures, including proper `From` address and `ENC()` encrypted credential handling.

### 3. Platform, Theme & Metadata Enhancements

- **AWS EC2 IMDSv2 Support (`#26`):** EC2 environment detection now supports Instance Metadata Service v2 (IMDSv2).
- **Responsive Theme Protection (`#27`):** WebUI decoration grid no longer overrides or stomps responsive theme layouts.
- **TLS Weak-Cipher Removal (`#477`):** Removed weak non-forward-secret `TLS_RSA_*` ciphers from Jetty/CMS and DTS Tomcat defaults (retaining ECDHE+AES-GCM) and added automatic cipher-list sanitization during upgrades (`installDts.xml`, `updateConfiguration.xml`).
- **JCR 2.0 Migration (`#163`):** Migrated `javax.jcr:jcr` from `1.0` (JSR-170) to `2.0` (JSR-283).
- **Metadata Extraction (`#333`, `#37`):** Extracts HTML `<title>` as a `dcterms:title` fallback in `PSMetadataExtractorService` (`#333`) and handles unbound XML prefixes leniently during RDFa extraction (`#37`).
- **Form Data Drop Down (`#351`):** Populates the Form widget "Select a widget" Data Drop Down from both `ArrayList` and legacy `assetTypes` responses.
- **Dual-Format Password Encoder (`#120`):** Migrated password hashing to Spring Security Crypto `DelegatingPasswordEncoder` (`{bcrypt}` with legacy `{SHA-256}` fallback).
- **DTS `rotateKey` Logging (`#28`):** Improved failure logging during DTS `rotateKey` operations.

---

## Bug Fixes

### Widgets & Delivery Tier (DTS)

- **Blog (`#399`, `#412`, `#415`, `#416`):**
  - Applied configured `Date Format Locale` in the Blog Post widget (`#399`).
  - Replaced `perc-blog-more-link` markers containing whitespace or NBSP (`#412`).
  - Honored `perc_hide_when_empty` on empty blogs instead of rendering sample content (`#415`), while still showing the sample content placeholder in edit mode (`#416`).
- **Calendar, Archive, Comments & Category List (`#198`, `#337`, `#339`, `#374`, `#402`, `#405`, `#410`, `#461`):**
  - Loaded `moment-with-locales` before FullCalendar so the Language option translates month and day names (`#402`).
  - Added `perc-list-last` class to the final event in Calendar 2.0 Event List (`#337`); fixed `PSCalendarMonthModel.getEvents` null contract (`#198`).
  - Parsed `numberEntries` as an integer in Archive List "List by months" layout (`#405`).
  - Honored `titleFormat` for comment title elements (`#410`), prevented comment list POSTs from replacing first-visit XSRF cookies (`#374`), and returned CSRF tokens on first visit while fixing an `error.html` redirect loop (`#339`).
  - Skipped edit-mode DTS calls, guarded view errors, and fixed the Fancytree CSS 404 in Category List (`#461`).
- **Directory — Organization / Department / Person (`#442`, `#444`, `#445`, `#448`):**
  - Rendered the department filter when a single organization is selected (`#448`).
  - Included organization name and spaced `streetAddress` in Department `schema.org` markup (`#445`).
  - Honored `Hide Organization` (`#444`) and `Hide Department Page` (`#442`) options in the Department widget.
- **Polls, Registration, Login & Like (`#360`, `#366`, `#380`, `#381`, `#382`, `#394`, `#432`, `#452`):**
  - Rendered `0%` and `(0/N)` for unvoted poll answers (`#381`), rendered answers with `asText()` instead of quoted `JsonNode.toString()` (`#380`), parsed `canuservote` as a boolean (`#382`), disabled caching of `canuservote` (`#432`), and synced `percPoll.js` error handling with `percPoll.min.js` (`#452`).
  - Kept the password reset form hidden on published Registration pages (`#394`).
  - Parsed JSON session responses in Login widget and membership views (`#366`).
  - Parsed Like widget count as an integer to fix wording and zero-count hiding (`#360`).
- **Search, Auto-Lists, RSS, Title, Tag List, Navigation, Slider, jQuery UI, P13n & DTS Core:**
  - Added timeout, error state, paging reduction, and JSON error logging to Search (`#473`).
  - Capped DTS metadata paging totals and page slices at `totalMaxResults` (`#429`) and eagerly fetched `PSDbMetadataProperty.textvalue` to prevent `LazyInitializationException` (`#418`).
  - Applied `Date Format Locale` and wrote item format inside list items for Image Auto-List (`#426`).
  - Stripped HTML tags in RSS descriptions when `itemRemoveHtml` is enabled (`#391`).
  - Rendered `<p>` instead of `<paragraph>` in the Title widget when wrapper format is Paragraph (`#388`, `#390`).
  - Emitted `tag_sort_option` as `orderBy` in Tag List `data-query` (`#384`, `#386`).
  - Wrote `'Navigate to'` Title Text into Navigation widget link `title` attributes (`#369`).
  - Rendered jQuery UI Widget scripts in `<head>` when Script Location is Head (`#357`).
  - Fixed invalid Velocity syntax in `percImageSlider` template (`#341`).
  - Propagated `Secure` flag when removing tracking cookies in `p13n-api` (`#52`).
  - Bundled `ZipSlipGuard` into `delivery-tier-distribution` JAR (`#66`).
  - Migrated JEXL widget templates to handle Jackson return types (`#153`, `#183`).

### Admin, WebUI & Search

- **Search Performance, CUI Search & Index Queue (`#495`, `#496`, `#499`):**
  - **Batched Recycler Filtering & Diagnostics (`#496`):** Replaced per-hit `isInRecycler` SQL loops in `PSSearchService` with chunked 500-ID batch queries (`IPSRecycleService.findRecycledIds`), added phase timing logs (`WARN` at `>= 5000ms`), `ERROR` context logging in `PSSearchRestService`, and raised `EXTENDED_SEARCH_TIMEOUT_MS` to 60s.
  - **`findLastCheckInOut` Full-Table Scan & CUI Search (`#499`):** Fixed overwritten `WHERE` clause and discarded `setMaxResults(1)` in `PSSystemService.findLastCheckInOut`; synced CUI search inputs on `afterkeydown`, trimmed/scoped criteria validation to prevent blind `query: ""` searches, and enabled re-searching while already on the Search Results tab.
  - **Search Index Queue Transaction Leak & Shutdown Hang (`#495`):** Scoped `@Transactional` to DB methods in `PSSearchIndexQueue` so `waitForPoll` no longer holds a HikariCP connection in an open transaction for 30 minutes; hardened `PSSearchIndexEventQueue` with `try/finally`, transient-error 5s backoff, and bounded 30s shutdown join.
- **Edit Mode & Tabs (`#459`, `#462`):** Isolated edit-mode DTS/CSRF calls and fixed dropdown reopen (`#462`); enabled Layout and Style tabs via jQuery UI tabs option (`#459`).
- **Gadgets & Assembly (`#255`, `#467`, `#475`, `#1161`):** Sent `searchFields` as a flat JSON object to fix Pages/Assets by Status gadget deserialization (`#255`); rendered valid JSON for `protectedRegionInformation` in `sys_assembly.vm` (`#467`); avoided nesting staging paths in widget `.ppkg` entries (`#475`); fixed dashboard proxy scheme fallback and spec retrieval logging (`#1161` legacy).
- **Rich Text, Selects, Browser & Categories (`#13`, `#324`, `#335`, `#1169`, `#1171`, `#1173`):**
  - Fixed RTE image insertion from Assets (`#13`).
  - Removed invalid `<div>` wrappers around `<select>` options and hardened `jquery.multiselect` (`#335`).
  - Fixed save feedback and leaf double-click in `perc_browser` (`#324`).
  - Fixed Categories tab Fancytree browser errors (`#1169` legacy), category name input validation alerts (`#1171` legacy), and stale user lock handling (`#1173` legacy).
- **SiteManage & Publishing (`#10`, `#287`, `#315`, `#332`, `#334`, `#356`):** Handled JSON null link IDs in managed link processing (`#356`), normalized theme region CSS paths containing `..` (`#334`), copied delivered files as raw bytes in `PSFileDeliveryHandler` (`#332`), resolved `PSPageUtils` autowire conflict (`#315`), and fixed `category.xml` path-guard / `SAXBuilder` regressions (`#287`).

### Upgrade, Installer & Platform

- **Windows DTS Service Startup (`#509`):** Fixed four root causes preventing `PercussionProductionDTS` and `PercussionStagingDTS` from starting post-install: isolated Procrun `PR_*` environment variables in `install-jetty-service.bat` and DTS service scripts, auto-detected `jvm.dll` across standalone JRE/JDK and bundled JDK 8 layouts, passed `-Djava.io.tmpdir` and explicit `NT AUTHORITY\LocalService` ACLs so rewritten config files stay readable, and aligned service JVM options/classpath with `TomcatStartup.bat` and `setenv.bat`.
- **Linux Jetty Forked-JVM Shutdown & PID Security (`#495`):** Updated `rxjetty.sh` and `StopJetty.sh` to stop `--exec` forked server JVMs gracefully first via exact `/proc/<pid>/cmdline` matching before stopping the `start.jar` launcher, and changed `/var/run/rxjetty/${SERVICE_NAME}` permissions in `install-jetty-service.sh` to `chmod 755` to satisfy Debian/Ubuntu `start-stop-daemon` pidfile checks.
- **Derby Upgrade ClassLoader Cleanup (`#507`):** Shut down the isolated embedded Derby engine and closed the dedicated `URLClassLoader` in `PSUpgradeDerby.execute()`'s `finally` block, preventing Windows JAR file-handle locks and classloader leaks across sequential database upgrades.
- **Hibernate JPA `CriteriaQuery` Fixes (`#501`):** Fixed four remaining `CriteriaQuery` migration bugs in `PSConfigStatusMgr` (`findLastSuccessfulConfigStatus`, `findConfigStatus`, `deleteConfigStatus`) and `PSSystemService.findSharedPropertiesByName` (restored `LIKE` wildcard matching).
- **Pre-8.1.5 Save-Assets Rescan Gate (`#484`):** Only forces a save-assets rescan when upgrading from pre-8.1.5 versions.
- **Installer & Service Fixes (`#125`, `#280`, `#283`, `#327`, `#1166`):** Fixed Windows service file permissions and Linux DTS service self-stop (`#327`), loaded embedded Derby via a dedicated class loader without reloading on the task class loader (`#280`, `#283`), disabled zip-bomb caps during installer self-extraction (`#125`), and fixed install failure on `buildid` (`#1166` legacy).
- **Jetty `init.d` & SSL (`#68`, `#207`, `#272`, `#278`):** Fixed `init.d` stop/start behavior with `start-stop-daemon` and DB ordering (`#68`, `#272`), closed an unterminated XML comment in `jetty-ssl-context.xml` (`#278`), and vendored `upstream/etc/jetty.xml` to silence `Ignored arg` warnings (`#207`).
- **ActiveMQ & CXF Configuration (`#204`, `#211`, `#213`, `#215`, `#217`):** Fixed XSD namespace/element bugs (`#211`, `#215`), added in-VM user credentials to `simpleAuthenticationPlugin` and `ConnectionFactory` (`#213`), declared `activemq-jaas` explicitly (`#217`), and dropped non-existent `verbose` property on CXF `LoggingFeature` (`#204`).
- **Core (`#196`, `#205`, `#64`):** Dropped dead Xerces-1/Xerces-2 feature URIs from `DocumentBuilderFactory` (`#205`), threw `IllegalArgumentException` on null in `PSJob.apply` / `PSUniqueValidator.setValueProvider` (`#196`), and fixed `Main.java` compile error (`#64`).

---

## Security Updates & CVEs Addressed

PercussionCMS v8.1.8 newly addresses **98 unique CVEs** (see [CVE_SUMMARY_v8.1.8.md](CVE_SUMMARY_v8.1.8.md) for the complete per-CVE table and excluded/documented-exception notes):

### 1. Intersoft Java 8 LTS Fork Backports (65 CVEs, Epic `#299` / PR `#323`)

To eliminate Maven Dependabot advisories while preserving Java 8 compatibility (`javax.*` namespace, bytecode `<= 52`), CVE patches from 2024–2026 were backported across 8 repositories published to GitHub Packages under `com.intsof.lts.*` (plus `org.apache.derby:10.14.2.1`), enforced by `enforce-banned-eol-dependencies` and monitored weekly via `.github/workflows/upstream-cve-watch.yml` and `fork-manifest.json`.

|         Family          |                       Coordinates & Tag                       |   Upstream Base    | CVEs Patched |                               Key CVEs                               |
|-------------------------|---------------------------------------------------------------|--------------------|-------------:|----------------------------------------------------------------------|
| **Eclipse Jetty**       | `com.intsof.lts.jetty:*:9.4.65.2` (`#319`)                    | `9.4.58.v20250814` |            9 | `CVE-2024-6763`, `CVE-2025-11143`, `CVE-2026-2332`..`CVE-2026-19203` |
| **Apache Tika**         | `com.intsof.lts.tika:*:2.9.4.1` (`#294`)                      | `2.9.4`            |            2 | `CVE-2025-54988`, `CVE-2025-66516`                                   |
| **Apache CXF**          | `com.intsof.lts.cxf:*:3.5.11.1` (`#295`)                      | `3.5.11`           |            8 | `CVE-2026-49875`, `CVE-2026-50645`..`CVE-2026-108039`                |
| **Apache Derby**        | `org.apache.derby:*:10.14.2.1` (`#296`)                       | `10.14.2.0`        |            1 | `CVE-2022-46337`                                                     |
| **Apache ActiveMQ**     | `com.intsof.lts.activemq:*:5.16.8.1` (`#307`)                 | `5.16.8`           |           13 | `CVE-2026-33227`..`CVE-2026-54475`                                   |
| **Spring Security**     | `com.intsof.lts.springframework.security:*:5.8.16.1` (`#308`) | `5.8.16`           |            5 | `CVE-2025-22228`, `CVE-2026-22732`..`CVE-2026-47838`                 |
| **Spring Framework**    | `com.intsof.lts.springframework:*:5.3.39.1` (`#309`)          | `5.3.39`           |           26 | `CVE-2016-1000027`, `CVE-2024-38816`..`CVE-2026-47884`               |
| **Apache Commons Lang** | `com.intsof.lts.commons:commons-lang:2.6.1` (`#318`)          | `2.6`              |            1 | `CVE-2025-48924`                                                     |

### 2. Removed & Replaced EOL Dependencies (8 CVEs)

- **Deprecated Secure Membership Removed (`#297`):** Deleted `@Deprecated` `deliverytiersuite/delivery-tier-suite/secure-membership` (`perc-secure-membership`) and `sys_resources/webapps/secure`, eliminating `spring-ldap-core` (`CVE-2026-41720`, `CVE-2023-46527`) and `spring-security-ldap`.
- **Jackrabbit JCR Commons Replaced (`#297`):** Replaced `jackrabbit-jcr-commons` in `PSQueryResultUtils`, `ValueUtil`, and `DeliveryProperty` in-repo (`CVE-2025-58782`) and banned the GAV.
- **Legacy Apache SOAP Removed & HttpClient 5 Migration (`#310`):** Deleted `soap:soap:2.3.1` (`CVE-2022-40705`, `CVE-2022-45378`) and migrated all `commons-httpclient:3.1` (`CVE-2012-5783`) consumers to Apache HttpClient `5.6.3` / HttpCore `5.4.3`.
- **OWASP ESAPI & AntiSamy Retired (`#161`, `#316`):** Removed `org.owasp.esapi:esapi:2.7.0.0` (eliminating `commons-configuration:1.10`, `CVE-2025-46392`) and `antisamy`; migrated `SecureStringUtils` to JDK 8 + `org.owasp.encoder:encoder:1.4.0`.
- **Jasypt Retired (`#120`, `#122`):** Replaced `jasypt:1.9.3` (`CVE-2019-17234`) with Spring Security Crypto `DelegatingPasswordEncoder`.
- **Additional EOL Replacements:** `json-lib` → Jackson (`#140`–`#150`), `jettison` → Jackson (`#112`, `#126`), `rhino` → Nashorn (`#185`), `jtds` → `mssql-jdbc` (`#179`), `sanselan` → Java shim (`#189`), `commons-collections:3.2.2` → `commons-collections4:4.5.0` (`#87`, `#177`), `commons-lang:2.6` → `commons-lang3:3.20.0` (`#85`, with `com.intsof.lts.commons:commons-lang:2.6.1` retained for Shindig), `javafaker` removed (`#99`, `#101`), `shiro-web` removed and banned (`#300`).

### 3. Direct Security Dependency Upgrades (12 CVEs)

- **Netty** `4.1.136.Final` → `4.1.137.Final` (`CVE-2026-75595`, `CVE-2026-75596`, `#245`)
- **Guava** `33.7.1-jre` → `33.7.2-jre` (`CVE-2026-102554`, `#300`)
- **ZooKeeper** `3.7.2` → `3.8.8` (`CVE-2024-23944`, `#300`)
- **Jakarta EL** `javax.el:3.0.0` → `jakarta.el:3.0.4` (`CVE-2021-28170`, `#300`)
- **Web Asset Dependencies (`#246`):** `lodash` `^4.18.1` (`CVE-2025-13465`, `CVE-2026-2950`, `CVE-2026-4800`), `requirejs` `^2.3.8` (`CVE-2024-38999`), `jquery-validation` `1.22.1` (`CVE-2025-3573`), `browserstack-runner` `~0.9.4` (`CVE-2026-49143`, `CVE-2026-49144`).

### 4. Proactive Runtime & Configuration Hardening (13 CVEs)

- **HotSpot Base64 Intrinsics (`CVE-2026-114938` "Java4Shell", `#289`):** Shipped `-XX:+IgnoreUnrecognizedVMOptions -XX:-UseBASE64Intrinsics` across CMS Jetty and DTS Tomcat/Procrun startup scripts, verified by `Base64IntrinsicsConfigAuditTest`.
- **ActiveMQ (`CVE-2023-46604`, `CVE-2025-27533`):** In-VM `vm://localhost` transport only (`<transportConnectors/>` empty) with `simpleAuthenticationPlugin`.
- **Tomcat 9 (`CVE-2020-1938` Ghostcat, `#132`):** `SecurityListener` enabled, `allowedRequestAttributesPattern` configured, AJP stripped.
- **Xerces JAXP (`CVE-2013-4002`, `#136`):** `PSDocumentBuilderFactoryImpl` & `PSTransformerFactoryImpl` enforce `disallow-doctype-decl=true` and `FEATURE_SECURE_PROCESSING`.
- **Hibernate ORM (`CVE-2019-14900`, `CVE-2020-25638`, `CVE-2026-0603`, `#224`) & Validator EL Hardening (`#493`):** `literal_handling_mode=bind`, `use_sql_comments=false`, `containsUnsafeIdentifierChar` guard, `ParameterMessageInterpolator` in `system/src/main/resources/META-INF/validation.xml` (disabling Unified EL evaluation while preserving `{parameter}` placeholder resolution as defense-in-depth), and `HibernateConfigAuditTest`.
- **Commons BeanUtils (`CVE-2014-0114`, `#110`):** `PSBeanUtilsSafe` blocking `class`/`classLoader` properties.
- **Commons Collections (`CVE-2015-6420`, `CVE-2015-7501`, `#177`):** `-Dorg.apache.commons.collections.enableUnsafeSerialization=false` at JVM startup.
- **MyFaces (`CVE-2010-2057`, `CVE-2011-4367`, `#157`):** `PSEnsureMyFacesSecret` startup process (`SECRET`, `COMPRESS_VIEW_STATE=false`, `strict_jar_in_filesystem=true`).
- **Security Headers & Firewall Documentation (`#95`, `#97`, `#165`):** Added `PSSecurityHeadersFilter` (CSP, HSTS, X-Frame-Options, X-Content-Type-Options, Referrer-Policy, Permissions-Policy) and documented legacy-client `StrictHttpFirewall` exceptions in DTS `security.xml`.
- **Tika / POI / PDFBox / XStream / Commons FileUpload & Compress (`#83`, `#90`, `#93`, `#106`, `#108`, `#128`, `#130`, `#138`, `#173`, `#175`):** Size/memory caps, `ZipSlipGuard`, and explicit class/parser allowlists.

### 5. CodeQL Static Analysis Remediation (`#8`–`#10`, `#32`–`#46`, `#50`–`#63`, `#70`, `#323`)

Closed CodeQL alerts across Java and JavaScript codebases, including:
- **Java:** `java/ldap-injection` (`#32`), `java/ssrf` (`#33`, `#323`), `java/tainted-numeric-cast` (`#34`), `java/zipslip` (`#35`, `#54`), `java/sql-injection` (`#36`), `java/path-injection` (`#10`, `#58`, `#50`), `java/xxe` & `java/unsafe-deserialization` (`#41`), `java/insecure-trustmanager` / `java/unsafe-hostname-verification` / `java/url-forward` / `java/redos` (`#45`), `java/http-response-splitting` / `java/error-message-exposure` / `java/unvalidated-url-redirection` / `java/regex-injection` / `java/xss` (`#50`), and `java/implicit-cast-in-compound-assignment` (`#51`).
- **JavaScript:** `js/incomplete-sanitization` (`#57`, `#62`) and `js/xss-through-dom` (`#60`, `#62`, `#70`).

---

## Dependency Changes (`v8.1.7` vs `v8.1.8`)

### Relocated & Upgraded Maven Dependencies

|       Library        |                       `v8.1.7`                       |                                `v8.1.8` (`HEAD`)                                |                           Notes                           |
|----------------------|------------------------------------------------------|---------------------------------------------------------------------------------|-----------------------------------------------------------|
| Eclipse Jetty        | `org.eclipse.jetty:*` `9.4.58.v20250814`             | `com.intsof.lts.jetty:*` **`9.4.65.2`**                                         | LTS fork + `jetty-bom`                                    |
| Spring Framework     | `org.springframework:*` `5.3.39`                     | `com.intsof.lts.springframework:*` **`5.3.39.1`**                               | LTS fork (`spring-messaging` added)                       |
| Spring Security      | `org.springframework.security:*` `5.8.16`            | `com.intsof.lts.springframework.security:*` **`5.8.16.1`**                      | LTS fork (`delivery-tier-suite`)                          |
| Apache CXF           | `org.apache.cxf:*` `3.5.11`                          | `com.intsof.lts.cxf:*` **`3.5.11.1`**                                           | LTS fork                                                  |
| Apache ActiveMQ      | `org.apache.activemq:*` `5.16.8`                     | `com.intsof.lts.activemq:*` **`5.16.8.1`**                                      | LTS fork (`activemq-jaas` added)                          |
| Apache Tika          | `org.apache.tika:*` `2.9.4`                          | `com.intsof.lts.tika:*` **`2.9.4.1`**                                           | LTS fork (`tika-langdetect-optimaize` added)              |
| Apache Derby         | `org.apache.derby:*` `10.14.2.0`                     | `org.apache.derby:*` **`10.14.2.1`**                                            | LTS fork (`github-intersoft-derby`)                       |
| Apache Commons Lang  | `commons-lang:commons-lang` `2.6`                    | `com.intsof.lts.commons:commons-lang` **`2.6.1`**                               | LTS fork (Shindig runtime); `commons-lang3:3.20.0` in CMS |
| Jackson              | `2.21.1`                                             | **`2.21.7`**                                                                    |                                                           |
| Netty                | `4.2.10.Final`                                       | **`4.1.137.Final`**                                                             | Re-aligned to 4.1.x + `netty-bom`                         |
| Apache Log4j 2       | `2.25.3`                                             | **`2.26.1`**                                                                    |                                                           |
| Apache POI           | `5.2.2`                                              | **`5.4.0`**                                                                     |                                                           |
| BouncyCastle         | `bc*-jdk18on` `1.83`                                 | `bc*-jdk15to18` **`1.85`**                                                      | Java 8 classifier alignment                               |
| Google Guava         | `33.5.0-jre`                                         | **`33.7.2-jre`**                                                                |                                                           |
| Hibernate Validator  | `6.2.3.Final` / `6.2.5.Final`                        | **`6.2.6.Final`**                                                               |                                                           |
| JSoup                | `1.22.1`                                             | **`1.23.2`**                                                                    |                                                           |
| JSON (`org.json`)    | `20251224`                                           | **`20260719`**                                                                  |                                                           |
| Apache Tomcat (DTS)  | `9.0.117`                                            | **`9.0.121`**                                                                   | `delivery-tier-suite`                                     |
| MariaDB Connector/J  | `3.5.7`                                              | **`3.5.11`**                                                                    | `delivery-tier-suite`                                     |
| MySQL Connector/J    | *(legacy 5.1.x in upgraded trees)*                   | **`8.4.0`**                                                                     | `com.mysql:mysql-connector-j`                             |
| Jakarta EL           | `javax.el:3.0.0`                                     | `jakarta.el` **`3.0.4`**                                                        | `javax.el` banned                                         |
| JCR API              | `javax.jcr:jcr` `1.0`                                | **`2.0`**                                                                       | JSR-283                                                   |
| Apache HttpClient    | `commons-httpclient:3.1` (`4.5.13` in redirect-tool) | `httpclient5` **`5.6.3`** / `httpcore5` **`5.4.3`** (`4.5.14` in redirect-tool) | `commons-httpclient:3.1` banned                           |
| Apache ZooKeeper     | `3.7.2`                                              | **`3.8.8`**                                                                     | Logback excluded                                          |
| Snappy Java / Junrar | *(transitive)*                                       | **`1.1.10.9`** / **`7.6.1`**                                                    | Explicit versions                                         |
| Jakarta Mail         | —                                                    | **`1.6.8`**                                                                     | `com.sun.mail:jakarta.mail`                               |
| OWASP Java Encoder   | —                                                    | **`1.4.0`**                                                                     | `org.owasp.encoder:encoder`                               |

### Removed Maven Dependencies

- `org.apache.shiro:shiro-web` (`2.1.0`, banned)
- `org.owasp.esapi:esapi` (`2.7.0.0`, banned) & `commons-configuration:1.10`
- `commons-httpclient:commons-httpclient` (`3.1`, banned)
- `soap:soap` (`2.3.1`, banned)
- `org.apache.jackrabbit:jackrabbit-jcr-commons` (`2.20.17` / `1.6.0`, banned)
- `org.springframework.security:spring-security-ldap` (`5.8.16`) & `spring-ldap-core`
- `commons-collections:commons-collections` (`3.2.2`)
- `org.jasypt:jasypt` (`1.9.3`)
- `org.codehaus.jettison:jettison` (`1.5.4`)
- `net.sf.json-lib:json-lib` (`2.4`) & `json-lib-ext-spring` (`1.0.2`)
- `net.sourceforge.jtds:jtds` (`1.3.1`)
- `org.mozilla:rhino` (`1.7.15.1`)
- `com.github.javafaker:javafaker` (`1.0.2`)

### JavaScript (`package.json`) Updates

|        Package        |                       Location                        |  `v8.1.7`   | `v8.1.8` (`HEAD`) |
|-----------------------|-------------------------------------------------------|-------------|-------------------|
| `express`             | `cui/package.json`                                    | `~4.19.2`   | **`~5.2.1`**      |
| `lodash`              | `cui/package.json`                                    | `>=4.17.21` | **`^4.18.1`**     |
| `requirejs`           | `cui/package.json`                                    | `^2.3.6`    | **`^2.3.8`**      |
| `browserstack-runner` | `cui/components/twitter-bootstrap-3.0.0/package.json` | `~0.0.12`   | **`~0.9.4`**      |
| `jquery-validation`   | `WebUI/war/jslib/profiles/3x/package.json`            | `1.19.5`    | **`1.22.1`**      |
| `moment`              | `WebUI/war/jslib/profiles/3x/package.json`            | `2.29.4`    | **`2.31.0`**      |

---

## Upgrade & Operator Notes

1. **Customized Jetty `jvm.ini` (ActiveMQ `#307`):** `system/Tools/jetty/defaults/start.d/jvm.ini` adds `-Dorg.apache.activemq.transport.VM_TRANSPORT_FACTORY_SCHEMES_ENABLED=broker,properties,xbean` under `--exec`. Upgraded installations with customized `jetty/base/start.d/jvm.ini` files **must retain or add this JVM option** so embedded ActiveMQ `vm://localhost?brokerConfig=xbean:activemq.xml` (`perc-mq.xml` / `jetty-env.xml`) initializes cleanly.
2. **MySQL 8 Driver & Connection Notes (`#5`):**
   - No `mysql_native_password` workaround is needed; `caching_sha2_password` works out of the box.
   - Connections with `useSSL=false` and `caching_sha2_password` require `allowPublicKeyRetrieval=true` in the JDBC URL (prefer TLS where possible).
   - MariaDB Connector/J does not accept `jdbc:mysql://` URLs; use `jdbc:mariadb://`.
   - Custom MySQL drivers placed in managed JDBC directories are replaced on upgrade; keep custom drivers outside those directories.
   - DTS upgrade backups (`PreInstall/Backups/<timestamp>/`) retain old connector JARs for reference only—do not restore them into MySQL 8 installations.
3. **TLS Weak-Cipher Sanitization (`#477`):** Upgrades automatically sanitize weak `TLS_RSA_*` ciphers from Jetty/Tomcat configurations. Verify custom reverse proxies or load balancers support ECDHE+AES-GCM suites.
4. **Pre-8.1.5 Save-Assets Rescan (`#484`):** Only upgrades from pre-8.1.5 versions trigger a forced save-assets rescan; upgrades from 8.1.5–8.1.7 skip the unnecessary rescan.
5. **JVM Base64 Intrinsic Flag (`#289`):** `-XX:+IgnoreUnrecognizedVMOptions -XX:-UseBASE64Intrinsics` is added to default JVM options for CMS and DTS to mitigate `CVE-2026-114938`. Preserve this flag in any custom service wrapper overrides.
6. **Build Operators (`settings-template.xml`):** Building from source requires the 8 `github-intersoft-*` GitHub Packages repositories documented in `settings-template.xml` (using `GITHUB_TOKEN` in CI).

---

## Testing & QA Automation

- Expanded Playwright QA widget test suite (`#253` / `#331`–`#450`) covering Archive List, Blog List, Blog Post, Calendar 2.0, Category List, Comments / Comments Form, Cookie Consent, Default Language, Directory (Organization/Department/Person), Event, File Auto-List, Form, Image Auto-List, Image Slider, jQuery UI, Like, Local Language, Login, Navigation, Page Auto List, Polls, Registration, Result, Rich Text, RSS, Secure Login, Simple Text, Social Buttons, Tag List, Title, and Twitter Cards.
- Added automated security/config audit tests (`HibernateConfigAuditTest`, `Base64IntrinsicsConfigAuditTest`), MySQL upgrade regression checks (`check-legacy-mysql-connector.py`, `test-mysql-connector-upgrade.py`), and targeted unit tests for search, `CriteriaQuery` migrations, and Windows DTS pre-install (`#495`, `#496`, `#499`, `#501`, `#509`).
- Fixed Windows unit-test portability in `PSSysAssemblyJQueryUiMacroTest` (CRLF-agnostic assertions, `#503`), `PSCalendarTwoWidgetLanguageTest` and `PSThemeServiceTest` (path-separator normalization and symlink `Assume` guards, `#505`), and `PSUpgradeDerbyTest` (Derby `URLClassLoader` cleanup and TCCL restoration, `#507`).
- Added Dependabot Java 8 ignore guardrails (`#19`, `#24`) and `enforce-banned-eol-dependencies` Maven Enforcer rule.

---

## Requirements

- **Java:** JDK 1.8.0 (Java 8) — Amazon Corretto 8 or OpenJDK 8 recommended.
- **Database & Browsers:** Supported databases (now including MySQL 8 with `caching_sha2_password` out of the box) and modern evergreen browsers.

