# PercussionCMS v8.1.8 Release Notes

## Overview

PercussionCMS **v8.1.8** delivers comprehensive Java 8 LTS security remediation (**98 unique CVEs newly addressed** across LTS dependency backports, EOL library retirements, direct upgrades, and runtime hardening), **MySQL 8** out-of-the-box authentication support, asynchronous asset reporting, and extensive widget, Delivery Tier (DTS), and WebUI stability fixes. Full compatibility with **Java 8 (JDK 1.8.0)** is maintained.

---

## Improvements & New Features

- **MySQL 8 Authentication Support (CMS & DTS) (`#39`, `#273`–`#276`):** Ships **MySQL Connector/J 8.4.0** (and MariaDB Connector/J `3.5.11` for DTS), purges legacy MySQL 5.1.x connectors during install/upgrade, and rewrites `com.mysql.jdbc.Driver` to `com.mysql.cj.jdbc.Driver` in datasource configs so MySQL 8 `caching_sha2_password` works out of the box.
- **Async Asset Reports (`#488`) & Reports Gadget UX (`#485`):** Asset reports now run as background async jobs with `jobstatus` polling; report buttons disable on click and show modal confirmation.
- **Report-Mail SMTP Diagnostics (`#482`):** Improved diagnostics for SMTP failures, `From` handling, and `ENC()` credentials.
- **TLS Hardening (`#477`):** Removed weak `TLS_RSA_*` ciphers from Jetty/CMS and DTS Tomcat defaults and added automatic cipher sanitization on upgrade.
- **AWS EC2 IMDSv2 Support (`#26`):** Updated EC2 detection to support Instance Metadata Service v2.
- **Responsive Theme Protection (`#27`):** WebUI decoration grid no longer overrides responsive theme layouts.
- **JCR 2.0 & Metadata Enhancements (`#163`, `#333`, `#37`, `#351`):** Migrated `javax.jcr:jcr` to `2.0` (JSR-283), added HTML `<title>` fallback for `dcterms:title`, made RDFa unbound XML prefix handling lenient, and fixed Form Data Drop Down widget list population.
- **Dual-Format Password Encoder (`#120`):** Migrated password encoding to Spring Security Crypto `DelegatingPasswordEncoder` (`{bcrypt}` with legacy `{SHA-256}` fallback).

---

## Bug Fixes

- **Widgets & Delivery Tier (DTS):**
  - **Blog & Archive:** Fixed Blog Post Date Format Locale (`#399`), `perc-blog-more-link` whitespace/NBSP markers (`#412`), `perc_hide_when_empty` (`#415`, `#416`), and Archive List `numberEntries` integer parsing (`#405`).
  - **Calendar, Comments & Category List:** Loaded `moment-with-locales` before FullCalendar for localized months/days (`#402`), added `perc-list-last` (`#337`), fixed `titleFormat` (`#410`) and first-visit CSRF/XSRF handling (`#339`, `#374`), and skipped edit-mode DTS calls + fixed Fancytree CSS 404 in Category List (`#461`).
  - **Directory:** Fixed department filter for single organization (`#448`), Department `schema.org` markup (`#445`), and `Hide Organization` / `Hide Department Page` options (`#442`, `#444`).
  - **Polls, Login, Registration & Like:** Fixed unvoted `0% (0/N)` display (`#381`), `asText()` answer rendering (`#380`), `canuservote` boolean parsing and no-cache (`#382`, `#432`), `percPoll.js` error sync (`#452`), Registration password reset form visibility (`#394`), Login JSON session parsing (`#366`), and Like count integer parsing (`#360`).
  - **Search, Auto-Lists, RSS, Title, Tag List & DTS Core:** Added Search timeout/error state/paging reduction (`#473`), capped metadata paging at `totalMaxResults` (`#429`), fixed `LazyInitializationException` on `PSDbMetadataProperty.textvalue` (`#418`), fixed Image Auto-List locale/format (`#426`), RSS `itemRemoveHtml` (`#391`), Title `<p>` wrapper (`#388`, `#390`), Tag List `orderBy` (`#384`, `#386`), Navigation link `title` (`#369`), jQuery UI `<head>` placement (`#357`), Image Slider Velocity syntax (`#341`), `p13n-api` `Secure` cookie flag (`#52`), and `ZipSlipGuard` packaging (`#66`).
- **Admin, WebUI & Search:**
  - Batched recycler filtering and added slow-search diagnostics/60s timeout (`#496`); fixed `PSSystemService.findLastCheckInOut` full-table scan and CUI Home screen search keyword/re-search bugs (`#499`); fixed `PSSearchIndexQueue` 30-minute MySQL transaction leak and shutdown hang (`#495`).
  - Isolated edit-mode DTS/CSRF calls and fixed dropdown reopen (`#462`); enabled Layout and Style tabs (`#459`); fixed Pages/Assets by Status `searchFields` deserialization (`#255`); fixed RTE image insertion from Assets (`#13`), `protectedRegionInformation` JSON (`#467`), widget `.ppkg` staging (`#475`), `perc_browser` save feedback (`#324`), `jquery.multiselect` (`#335`), Categories Fancytree/validation (`#1169`, `#1171`), and stale user locks (`#1173`).
- **Upgrade, Installer & Platform:**
  - Fixed Windows DTS service startup failures (Procrun `PR_*` env isolation, `jvm.dll` auto-detection, `LocalService` ACLs & `java.io.tmpdir`, aligned JVM options/classpath, `#509`) and Linux Jetty `rxjetty.sh` / `StopJetty.sh` `--exec` forked JVM shutdown (`#495`).
  - Fixed remaining Hibernate `CriteriaQuery` migration bugs in `PSConfigStatusMgr` and `PSSystemService` (`#501`) and closed dedicated Derby `URLClassLoader` / isolated engine after upgrade (`#507`).
  - Gated forced save-assets rescan to pre-8.1.5 upgrades only (`#484`); fixed Windows/Linux DTS service permissions and self-stop (`#327`); fixed Jetty `init.d` start/stop (`#68`, `#272`) and `jetty-ssl-context.xml` (`#278`); fixed Derby installer classloader (`#280`, `#283`) and ActiveMQ XSD/JAAS config (`#211`, `#213`, `#215`, `#217`).

---

## Security Updates & CVEs Addressed

**98 unique CVEs** were newly addressed across four layers:

### Intersoft Java 8 LTS Fork Backports (65 CVEs, `#323`)

Backported upstream 2024–2026 CVE patches while maintaining JDK 1.8.0 compatibility (`com.intsof.lts.*` + `org.apache.derby:10.14.2.1`):

- **Eclipse Jetty** `9.4.65.2` (9 CVEs): `CVE-2024-6763`, `CVE-2025-11143`, `CVE-2026-2332`, `CVE-2026-6790`, `CVE-2026-10050`, `CVE-2026-18659`, `CVE-2026-18660`, `CVE-2026-18662`, `CVE-2026-19203`
- **Apache Tika** `2.9.4.1` (2 CVEs): `CVE-2025-54988`, `CVE-2025-66516`
- **Apache CXF** `3.5.11.1` (8 CVEs): `CVE-2026-49875`, `CVE-2026-50645`, `CVE-2026-54225`, `CVE-2026-57819`, `CVE-2026-64958`, `CVE-2026-78384`, `CVE-2026-107937`, `CVE-2026-108039`
- **Apache Derby** `10.14.2.1` (1 CVE): `CVE-2022-46337`
- **Apache ActiveMQ** `5.16.8.1` (13 CVEs): `CVE-2026-33227`, `CVE-2026-34197`, `CVE-2026-39304`, `CVE-2026-40466`, `CVE-2026-41043`, `CVE-2026-41044`, `CVE-2026-42588`, `CVE-2026-45505`, `CVE-2026-49270`, `CVE-2026-49434`, `CVE-2026-50734`, `CVE-2026-53917`, `CVE-2026-54475`
- **Spring Security** `5.8.16.1` (5 CVEs): `CVE-2025-22228`, `CVE-2026-22732`, `CVE-2026-22746`, `CVE-2026-41706`, `CVE-2026-47838`
- **Spring Framework** `5.3.39.1` (26 CVEs): `CVE-2016-1000027`, `CVE-2024-38816`, `CVE-2024-38819`, `CVE-2024-38820`, `CVE-2024-38828`, `CVE-2025-22233`, `CVE-2025-41242`, `CVE-2025-41249`, `CVE-2026-22735`, `CVE-2026-22737`, `CVE-2026-22741`, `CVE-2026-22745`, `CVE-2026-41841`–`CVE-2026-41846`, `CVE-2026-41848`–`CVE-2026-41853`, `CVE-2026-41855`, `CVE-2026-47884`
- **Apache Commons Lang** `2.6.1` (1 CVE): `CVE-2025-48924`

### Removed / Replaced EOL Dependencies (8 CVEs)

- Retired `perc-secure-membership` / `webapps/secure` (`spring-ldap-core`: `CVE-2026-41720`, `CVE-2023-46527`), `jackrabbit-jcr-commons` (`CVE-2025-58782`), legacy Apache `soap:soap` (`CVE-2022-40705`, `CVE-2022-45378`), `commons-httpclient:3.1` → `httpclient5:5.6.3` (`CVE-2012-5783`), OWASP `esapi` / `commons-configuration:1.10` → `owasp.encoder:1.4.0` (`CVE-2025-46392`), `jasypt` (`CVE-2019-17234`), `antisamy`, `shiro-web`, `json-lib`, `jettison`, `rhino`, `jtds`, `commons-collections:3.2.2`, and `javafaker`.

### Direct Dependency Upgrades (12 CVEs) & Proactive Runtime Hardening (13 CVEs)

- **Upgrades:** Netty `4.1.137.Final` (`CVE-2026-75595`, `CVE-2026-75596`), Guava `33.7.2-jre` (`CVE-2026-102554`), ZooKeeper `3.8.8` (`CVE-2024-23944`), Jakarta EL `3.0.4` (`CVE-2021-28170`), and web assets (`lodash` `^4.18.1`, `requirejs` `^2.3.8`, `jquery-validation` `1.22.1`, `browserstack-runner` `~0.9.4`).
- **Runtime Hardening:** Added `-XX:+IgnoreUnrecognizedVMOptions -XX:-UseBASE64Intrinsics` defaults for `CVE-2026-114938` ("Java4Shell", `#289`); switched Hibernate Validator `validation.xml` to `ParameterMessageInterpolator` to disable EL evaluation (`#493`); hardened ActiveMQ (`CVE-2023-46604`, `CVE-2025-27533`), Tomcat 9 (`CVE-2020-1938`), Xerces JAXP (`CVE-2013-4002`), Hibernate ORM (`CVE-2019-14900`, `CVE-2020-25638`, `CVE-2026-0603`), Commons BeanUtils (`CVE-2014-0114`), Commons Collections (`CVE-2015-6420`, `CVE-2015-7501`), and MyFaces (`CVE-2010-2057`, `CVE-2011-4367`).
- **CodeQL Remediation:** Closed Java and JavaScript static-analysis alerts across SQLi, XSS/DOM-XSS, Path Injection, ZipSlip, SSRF, XXE, Unsafe Deserialization, LDAP Injection, ReDoS, Open Redirect, and Insecure TrustManager/Hostname Verification.

---

## Key Dependency Updates

- **LTS Forks:** Jetty `9.4.65.2`, Spring Framework `5.3.39.1`, Spring Security `5.8.16.1`, CXF `3.5.11.1`, ActiveMQ `5.16.8.1`, Tika `2.9.4.1`, Derby `10.14.2.1`, Commons Lang `2.6.1`
- **Core Libraries:** Jackson `2.21.7`, Netty `4.1.137.Final`, Log4j 2 `2.26.1`, Apache POI `5.4.0`, BouncyCastle `bc*-jdk15to18` `1.85`, Guava `33.7.2-jre`, JSoup `1.23.2`, Tomcat (DTS) `9.0.121`, MySQL Connector/J `8.4.0`, MariaDB Connector/J `3.5.11`, HttpClient 5 `5.6.3`, ZooKeeper `3.8.8`

---

## Upgrade & Operator Notes

- **Customized Jetty `jvm.ini` (`#307`):** Ensure `-Dorg.apache.activemq.transport.VM_TRANSPORT_FACTORY_SCHEMES_ENABLED=broker,properties,xbean` is present under `--exec` in `jetty/base/start.d/jvm.ini` so embedded ActiveMQ initializes cleanly.
- **MySQL 8 (`#5`):** Legacy MySQL connectors in managed JDBC directories are automatically removed on upgrade. Non-TLS `caching_sha2_password` connections (`useSSL=false`) require `allowPublicKeyRetrieval=true` in the JDBC URL.
- **TLS Ciphers (`#477`):** Weak `TLS_RSA_*` ciphers are stripped on upgrade; ensure reverse proxies support ECDHE+AES-GCM.
- **JVM Base64 Intrinsics (`#289`):** Retain `-XX:+IgnoreUnrecognizedVMOptions -XX:-UseBASE64Intrinsics` in custom service wrapper overrides.

---

## Requirements

- **Java Version:** JDK 1.8.0 (Java 8) — Amazon Corretto 8 or OpenJDK 8 recommended.

**Full Changelog:** https://github.com/intersoftdatalabs-in/percussioncms-java8/compare/v8.1.7...v8.1.8
