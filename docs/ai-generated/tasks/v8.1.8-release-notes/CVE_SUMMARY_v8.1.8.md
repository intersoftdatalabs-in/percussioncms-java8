# PercussionCMS v8.1.8 — Security & CVE Summary

This ledger catalogs the **98 unique CVEs** newly addressed between `v8.1.7` and `v8.1.8` (`HEAD` on `main`), grouped by resolution mechanism:

- **65 CVEs** patched via **Intersoft Java 8 LTS Backports** (`com.intsof.lts.*` and `org.apache.derby:10.14.2.1`) tracked in `fork-manifest.json`
- **12 CVEs** resolved via **Direct Dependency Upgrades** (Maven and web asset dependencies)
- **8 CVEs** eliminated via **Removed / Replaced EOL Dependencies**
- **13 CVEs** mitigated via **Proactive Runtime & Configuration Hardening** (JVM flags, container/framework configs, input guards)

> **Note on Legacy & Runtime-Mitigated CVEs:** In addition to the 98 CVEs listed below, `docs/SECURITY-MITIGATIONS.md` and `owasp-suppressions.xml` document configuration- and application-layer mitigations across `T2.1`–`T2.20` for historical CVEs in Java 8-pinned libraries where no upstream Java 8 patch exists. Runtime-mitigated CVEs are labeled separately from patched/upgraded/removed CVEs below.

---

## Summary by Resolution Mechanism

|               Mechanism               |  Count |                                                                                Key Components                                                                                |
|---------------------------------------|-------:|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Intersoft Java 8 LTS Backports        |     65 | Jetty (9), Tika (2), CXF (8), Derby (1), ActiveMQ (13), Spring Security (5), Spring Framework (26), Commons Lang (1)                                                         |
| Direct Dependency Upgrades            |     12 | Netty (2), `lodash` (3), `requirejs` (1), `jquery-validation` (1), `browserstack-runner` (2), Guava (1), ZooKeeper (1), Jakarta EL (1)                                       |
| Removed / Replaced EOL Dependencies   |      8 | Spring LDAP / `perc-secure-membership` (2), Jackrabbit JCR Commons (1), Apache SOAP (2), Commons HttpClient 3.1 (1), ESAPI / Commons Configuration (1), Jasypt (1)           |
| Proactive Runtime Mitigations         |     13 | HotSpot JVM Base64 intrinsic (1), ActiveMQ in-VM (2), Commons BeanUtils (1), Commons Collections (2), Tomcat 9 Ghostcat (1), Xerces JAXP (1), Hibernate ORM (3), MyFaces (2) |
| **Total Unique CVEs Newly Addressed** | **98** |                                                                                                                                                                              |

*(Note: See [Excluded / Documented-Exception Items](#excluded--documented-exception-items-not-counted-above) for items intentionally excluded from the 98-CVE tally.)*

---

## 1. Intersoft Java 8 LTS Fork Backports (65 CVEs)

All 8 LTS forks are tracked in `fork-manifest.json`, enforced via `enforce-banned-eol-dependencies`, and monitored weekly via `.github/workflows/upstream-cve-watch.yml`.

### Eclipse Jetty — `com.intsof.lts.jetty:*:9.4.65.2` (9 CVEs, PR `#319` / `#322` / `#323`)

Upstream base: `9.4.58.v20250814` (`org.eclipse.jetty:*`)

|      CVE ID      |          Component           |       Resolution / Version        |      PR / Reference      |
|------------------|------------------------------|-----------------------------------|--------------------------|
| `CVE-2024-6763`  | Eclipse Jetty (`jetty-http`) | `com.intsof.lts.jetty:*:9.4.65.2` | `#319` / `#322` / `#323` |
| `CVE-2025-11143` | Eclipse Jetty (`jetty-*`)    | `com.intsof.lts.jetty:*:9.4.65.2` | `#319` / `#322` / `#323` |
| `CVE-2026-2332`  | Eclipse Jetty (`jetty-*`)    | `com.intsof.lts.jetty:*:9.4.65.2` | `#319` / `#322` / `#323` |
| `CVE-2026-6790`  | Eclipse Jetty (`jetty-*`)    | `com.intsof.lts.jetty:*:9.4.65.2` | `#319` / `#322` / `#323` |
| `CVE-2026-10050` | Eclipse Jetty (`jetty-*`)    | `com.intsof.lts.jetty:*:9.4.65.2` | `#319` / `#322` / `#323` |
| `CVE-2026-18659` | Eclipse Jetty (`jetty-*`)    | `com.intsof.lts.jetty:*:9.4.65.2` | `#319` / `#322` / `#323` |
| `CVE-2026-18660` | Eclipse Jetty (`jetty-*`)    | `com.intsof.lts.jetty:*:9.4.65.2` | `#319` / `#322` / `#323` |
| `CVE-2026-18662` | Eclipse Jetty (`jetty-*`)    | `com.intsof.lts.jetty:*:9.4.65.2` | `#319` / `#322` / `#323` |
| `CVE-2026-19203` | Eclipse Jetty (`jetty-*`)    | `com.intsof.lts.jetty:*:9.4.65.2` | `#319` / `#322` / `#323` |

### Apache Tika — `com.intsof.lts.tika:*:2.9.4.1` (2 CVEs, PR `#294` / `#302` / `#323`)

Upstream base: `2.9.4` (`org.apache.tika:*`)

|      CVE ID      |                      Component                      |      Resolution / Version       |      PR / Reference      |
|------------------|-----------------------------------------------------|---------------------------------|--------------------------|
| `CVE-2025-54988` | Apache Tika (`tika-core`, `tika-parser-pdf-module`) | `com.intsof.lts.tika:*:2.9.4.1` | `#294` / `#302` / `#323` |
| `CVE-2025-66516` | Apache Tika (`tika-core`, `tika-parser-pdf-module`) | `com.intsof.lts.tika:*:2.9.4.1` | `#294` / `#302` / `#323` |

### Apache CXF — `com.intsof.lts.cxf:*:3.5.11.1` (8 CVEs, PR `#295` / `#303` / `#323`)

Upstream base: `3.5.11` (`org.apache.cxf:*`)

|      CVE ID       |                    Component                     |      Resolution / Version       |      PR / Reference      |
|-------------------|--------------------------------------------------|---------------------------------|--------------------------|
| `CVE-2026-49875`  | Apache CXF (`cxf-core`)                          | `com.intsof.lts.cxf:*:3.5.11.1` | `#295` / `#303` / `#323` |
| `CVE-2026-50645`  | Apache CXF (`cxf-core`)                          | `com.intsof.lts.cxf:*:3.5.11.1` | `#295` / `#303` / `#323` |
| `CVE-2026-54225`  | Apache CXF (`cxf-core`)                          | `com.intsof.lts.cxf:*:3.5.11.1` | `#295` / `#303` / `#323` |
| `CVE-2026-57819`  | Apache CXF (`cxf-rt-frontend-jaxrs`)             | `com.intsof.lts.cxf:*:3.5.11.1` | `#295` / `#303` / `#323` |
| `CVE-2026-64958`  | Apache CXF (`cxf-core`, `cxf-rt-frontend-jaxrs`) | `com.intsof.lts.cxf:*:3.5.11.1` | `#295` / `#303` / `#323` |
| `CVE-2026-78384`  | Apache CXF (`cxf-core`)                          | `com.intsof.lts.cxf:*:3.5.11.1` | `#295` / `#303` / `#323` |
| `CVE-2026-107937` | Apache CXF (`cxf-core`)                          | `com.intsof.lts.cxf:*:3.5.11.1` | `#295` / `#303` / `#323` |
| `CVE-2026-108039` | Apache CXF (`cxf-core`)                          | `com.intsof.lts.cxf:*:3.5.11.1` | `#295` / `#303` / `#323` |

### Apache Derby — `org.apache.derby:*:10.14.2.1` (1 CVE, PR `#296` / `#304` / `#323`)

Upstream base: `10.14.2.0` (`branches/10.14` `r1929838`, `DERBY-7147`)

|      CVE ID      |       Component        |      Resolution / Version      |      PR / Reference      |
|------------------|------------------------|--------------------------------|--------------------------|
| `CVE-2022-46337` | Apache Derby (`derby`) | `org.apache.derby:*:10.14.2.1` | `#296` / `#304` / `#323` |

### Apache ActiveMQ — `com.intsof.lts.activemq:*:5.16.8.1` (13 CVEs, PR `#307` / `#311` / `#323`)

Upstream base: `5.16.8` (`org.apache.activemq:*`)

|      CVE ID      |                       Component                        |         Resolution / Version         |      PR / Reference      |
|------------------|--------------------------------------------------------|--------------------------------------|--------------------------|
| `CVE-2026-33227` | Apache ActiveMQ (`activemq-client`, `activemq-broker`) | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-34197` | Apache ActiveMQ (`activemq-broker`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-39304` | Apache ActiveMQ (`activemq-client`, `activemq-broker`) | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-40466` | Apache ActiveMQ (`activemq-broker`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-41043` | Apache ActiveMQ (`activemq-broker`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-41044` | Apache ActiveMQ (`activemq-broker`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-42588` | Apache ActiveMQ (`activemq-broker`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-45505` | Apache ActiveMQ (`activemq-broker`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-49270` | Apache ActiveMQ (`activemq-broker`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-49434` | Apache ActiveMQ (`activemq-broker`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-50734` | Apache ActiveMQ (`activemq-client`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-53917` | Apache ActiveMQ (`activemq-client`, `activemq-broker`) | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |
| `CVE-2026-54475` | Apache ActiveMQ (`activemq-broker`)                    | `com.intsof.lts.activemq:*:5.16.8.1` | `#307` / `#311` / `#323` |

### Spring Security — `com.intsof.lts.springframework.security:*:5.8.16.1` (5 CVEs, PR `#308` / `#323`)

Upstream base: `5.8.16` (`org.springframework.security:*`)

|      CVE ID      |                 Component                  |                                 Resolution / Version                                 | PR / Reference  |
|------------------|--------------------------------------------|--------------------------------------------------------------------------------------|-----------------|
| `CVE-2025-22228` | Spring Security (`spring-security-crypto`) | `com.intsof.lts.springframework.security:*:5.8.16.1` (also guarded in Wave 0 `#300`) | `#308` / `#323` |
| `CVE-2026-22732` | Spring Security (`spring-security-web`)    | `com.intsof.lts.springframework.security:*:5.8.16.1`                                 | `#308` / `#323` |
| `CVE-2026-22746` | Spring Security (`spring-security-core`)   | `com.intsof.lts.springframework.security:*:5.8.16.1`                                 | `#308` / `#323` |
| `CVE-2026-41706` | Spring Security (`spring-security-web`)    | `com.intsof.lts.springframework.security:*:5.8.16.1`                                 | `#308` / `#323` |
| `CVE-2026-47838` | Spring Security (`spring-security-web`)    | `com.intsof.lts.springframework.security:*:5.8.16.1`                                 | `#308` / `#323` |

### Spring Framework — `com.intsof.lts.springframework:*:5.3.39.1` (26 CVEs, PR `#309` / `#313` / `#323`)

Upstream base: `5.3.39` (`org.springframework:*`)

|       CVE ID       |                     Component                     |            Resolution / Version             |      PR / Reference      |
|--------------------|---------------------------------------------------|---------------------------------------------|--------------------------|
| `CVE-2016-1000027` | Spring Framework (`spring-web`)                   | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2024-38816`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2024-38819`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2024-38820`   | Spring Framework (`spring-web`, `spring-context`) | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2024-38828`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2025-22233`   | Spring Framework (`spring-context`)               | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2025-41242`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2025-41249`   | Spring Framework (`spring-core`)                  | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-22735`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-22737`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-22741`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-22745`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41841`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41842`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41843`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41844`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41845`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41846`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41848`   | Spring Framework (`spring-core`)                  | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41849`   | Spring Framework (`spring-expression`)            | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41850`   | Spring Framework (`spring-expression`)            | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41851`   | Spring Framework (`spring-expression`)            | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41852`   | Spring Framework (`spring-expression`)            | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41853`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-41855`   | Spring Framework (`spring-jms`)                   | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |
| `CVE-2026-47884`   | Spring Framework (`spring-webmvc`)                | `com.intsof.lts.springframework:*:5.3.39.1` | `#309` / `#313` / `#323` |

### Apache Commons Lang — `com.intsof.lts.commons:commons-lang:2.6.1` (1 CVE, PR `#318` / `#320` / `#323`)

Upstream base: `2.6` (`commons-lang:commons-lang`) — retained for Shindig 2.5 runtime compatibility; `commons-lang3` (`3.20.0`) replaces `commons-lang` 2.6 in Percussion modules (`#85`).

|      CVE ID      |              Component               |            Resolution / Version             |      PR / Reference      |
|------------------|--------------------------------------|---------------------------------------------|--------------------------|
| `CVE-2025-48924` | Apache Commons Lang (`commons-lang`) | `com.intsof.lts.commons:commons-lang:2.6.1` | `#318` / `#320` / `#323` |

---

## 2. Direct Dependency Upgrades (12 CVEs)

|      CVE ID       |                      Component                      |      Category      |              Resolution / Version              | PR / Reference  |
|-------------------|-----------------------------------------------------|--------------------|------------------------------------------------|-----------------|
| `CVE-2026-75595`  | Netty (`io.netty:netty-handler`)                    | Dependency Upgrade | Bumped `4.1.136.Final` → `4.1.137.Final`       | `#245`          |
| `CVE-2026-75596`  | Netty (`io.netty:netty-handler`)                    | Dependency Upgrade | Bumped `4.1.136.Final` → `4.1.137.Final`       | `#245`          |
| `CVE-2025-13465`  | `lodash` (`cui`)                                    | Dependency Upgrade | Bumped `>=4.17.21` → `^4.18.1`                 | `#246`          |
| `CVE-2026-2950`   | `lodash` (`cui`)                                    | Dependency Upgrade | Bumped `>=4.17.21` → `^4.18.1`                 | `#246`          |
| `CVE-2026-4800`   | `lodash` (`cui`)                                    | Dependency Upgrade | Bumped `>=4.17.21` → `^4.18.1`                 | `#246`          |
| `CVE-2024-38999`  | `requirejs` (`cui`)                                 | Dependency Upgrade | Bumped `^2.3.6` → `^2.3.8`                     | `#246`          |
| `CVE-2025-3573`   | `jquery-validation` (`WebUI`)                       | Dependency Upgrade | Bumped `1.19.5` → `1.22.1`                     | `#246`          |
| `CVE-2026-49143`  | `browserstack-runner` (`cui`)                       | Dependency Upgrade | Bumped `~0.0.12` → `~0.9.4`                    | `#246`          |
| `CVE-2026-49144`  | `browserstack-runner` (`cui`)                       | Dependency Upgrade | Bumped `~0.0.12` → `~0.9.4`                    | `#246`          |
| `CVE-2026-102554` | Google Guava (`com.google.guava:guava`)             | Dependency Upgrade | Bumped `33.7.1-jre` → `33.7.2-jre`             | `#300` (Wave 0) |
| `CVE-2024-23944`  | Apache ZooKeeper (`org.apache.zookeeper:zookeeper`) | Dependency Upgrade | Bumped `3.7.2` → `3.8.8` (Logback excluded)    | `#300` (Wave 0) |
| `CVE-2021-28170`  | Jakarta EL (`org.glassfish:jakarta.el`)             | Dependency Upgrade | Replaced `javax.el:3.0.0` → `jakarta.el:3.0.4` | `#300` (Wave 0) |

---

## 3. Removed / Replaced EOL Dependencies (8 CVEs)

|      CVE ID      |                      Component                       |      Category      |                                          Resolution / Version                                           |      PR / Reference      |
|------------------|------------------------------------------------------|--------------------|---------------------------------------------------------------------------------------------------------|--------------------------|
| `CVE-2026-41720` | Spring LDAP (`spring-ldap-core@2.4.4`)               | Removed Dependency | Retired `perc-secure-membership` & `webapps/secure` (previously guarded in `#300`)                      | `#297` / `#305` / `#323` |
| `CVE-2023-46527` | Spring LDAP (`spring-ldap-core@2.4.4`)               | Removed Dependency | Mitigated via `LdapEncoder.filterEncode` (`#134`), then removed with `perc-secure-membership` (`#297`)  | `#134` / `#297`          |
| `CVE-2025-58782` | Apache Jackrabbit (`jackrabbit-jcr-commons@2.20.17`) | Removed Dependency | Replaced `RowIteratorAdapter`/`ValueFactoryImpl` in-repo & banned GAV                                   | `#297` / `#305` / `#323` |
| `CVE-2022-40705` | Apache SOAP (`soap:soap@2.3.1`)                      | Removed Dependency | Deleted legacy SOAP handlers/descriptors & banned GAV                                                   | `#310` / `#314` / `#323` |
| `CVE-2022-45378` | Apache SOAP (`soap:soap@2.3.1`)                      | Removed Dependency | Deleted legacy SOAP handlers/descriptors & banned GAV                                                   | `#310` / `#314` / `#323` |
| `CVE-2012-5783`  | Commons HttpClient (`commons-httpclient@3.1`)        | Removed Dependency | Migrated all consumers to `httpclient5:5.6.3` & banned GAV                                              | `#310` / `#314` / `#323` |
| `CVE-2025-46392` | Commons Configuration (`commons-configuration@1.10`) | Removed Dependency | Retired `org.owasp.esapi:esapi:2.7.0.0` (migrated `SecureStringUtils` to JDK 8 + `owasp.encoder:1.4.0`) | `#316` / `#317` / `#323` |
| `CVE-2019-17234` | Jasypt (`org.jasypt:jasypt@1.9.3`)                   | Removed Dependency | Replaced with Spring Security Crypto `DelegatingPasswordEncoder` (`BCrypt`) and removed `jasypt`        | `#120` / `#122`          |

---

## 4. Proactive Runtime & Configuration Mitigations (13 CVEs)

|      CVE ID       |                    Component                     |      Category      |                                                      Resolution / Version                                                      | PR / Reference  |
|-------------------|--------------------------------------------------|--------------------|--------------------------------------------------------------------------------------------------------------------------------|-----------------|
| `CVE-2026-114938` | HotSpot JVM (`Base64.Decoder` AVX-512 intrinsic) | Runtime Mitigation | Added `-XX:+IgnoreUnrecognizedVMOptions -XX:-UseBASE64Intrinsics` defaults                                                     | `#289`          |
| `CVE-2023-46604`  | ActiveMQ (`activemq-openwire-legacy`)            | Runtime Mitigation | `<transportConnectors/>` empty; in-VM `vm://localhost` only                                                                    | `#167` / `#307` |
| `CVE-2025-27533`  | ActiveMQ (`activemq-openwire-legacy`)            | Runtime Mitigation | `<transportConnectors/>` empty; in-VM `vm://localhost` only                                                                    | `#167` / `#307` |
| `CVE-2014-0114`   | Apache Commons BeanUtils (`1.11.0`)              | Runtime Mitigation | `PSBeanUtilsSafe` wrapper blocking `class`/`classLoader` properties                                                            | `#110`          |
| `CVE-2015-6420`   | Apache Commons Collections (`3.2.2`)             | Runtime Mitigation | `-Dorg.apache.commons.collections.enableUnsafeSerialization=false` at JVM startup                                              | `#177`          |
| `CVE-2015-7501`   | Apache Commons Collections (`3.2.2`)             | Runtime Mitigation | `-Dorg.apache.commons.collections.enableUnsafeSerialization=false` at JVM startup                                              | `#177`          |
| `CVE-2020-1938`   | Apache Tomcat 9 (Ghostcat)                       | Runtime Mitigation | AJP absent/stripped (`PSUpgradeRemoveTomcatAJP`), `SecurityListener` enabled, `allowedRequestAttributesPattern`                | `#132`          |
| `CVE-2013-4002`   | Apache Xerces (`xercesImpl@2.12.2`)              | Runtime Mitigation | `PSDocumentBuilderFactoryImpl` & `PSTransformerFactoryImpl` enforce `disallow-doctype-decl=true` & `FEATURE_SECURE_PROCESSING` | `#136`          |
| `CVE-2019-14900`  | Hibernate ORM (`hibernate-core@5.6.15.Final`)    | Runtime Mitigation | `hibernate.criteria.literal_handling_mode=bind` across all configs + `HibernateConfigAuditTest`                                | `#224`          |
| `CVE-2020-25638`  | Hibernate ORM (`hibernate-core@5.6.15.Final`)    | Runtime Mitigation | `hibernate.use_sql_comments=false` + `HibernateConfigAuditTest`                                                                | `#224`          |
| `CVE-2026-0603`   | Hibernate ORM (`hibernate-core@5.6.15.Final`)    | Runtime Mitigation | `PSRoleService.containsUnsafeIdentifierChar` guard on String `@Id` inputs (`PSMetadata.key`)                                   | `#224`          |
| `CVE-2010-2057`   | Apache MyFaces (`myfaces-impl@2.3.11`)           | Runtime Mitigation | `PSEnsureMyFacesSecret` startup process (`SECRET`, `COMPRESS_VIEW_STATE=false`, `strict_jar_in_filesystem=true`)               | `#157`          |
| `CVE-2011-4367`   | Apache MyFaces (`myfaces-impl@2.3.11`)           | Runtime Mitigation | `PSEnsureMyFacesSecret` startup process (`strict_jar_in_filesystem=true`)                                                      | `#157`          |

---

## Excluded / Documented-Exception Items (Not Counted Above)

The following items are intentionally excluded from the **98-CVE** newly-resolved tally:

- **Already Fixed in `v8.1.7` Baseline:** Hibernate Validator `6.2.0.Final+` fixes predated the `v8.1.7` baseline (`6.2.3.Final` / `6.2.5.Final`) and are therefore not counted as newly resolved by the `6.2.6.Final` bump.
- **Documented Legacy-Client Exceptions (Not Runtime Mitigations):** DTS membership's `WEB-INF/security.xml` retains `StrictHttpFirewall` relaxations (`#165`) for legacy client compatibility; these are documented exceptions rather than protective runtime controls.
- **Misattributed / Unverified Xerces Entries:** A Bouncy Castle CVE (`bcprov-jdk18on` in `owasp-suppressions.xml`) and an unverified Xerces reference from PR `#136` were removed from Xerces JAXP hardening, leaving only `CVE-2013-4002` under Xerces.
- **Hibernate Validator Message Interpolator (`#493`):** `system/src/main/resources/META-INF/validation.xml` was switched from `ResourceBundleMessageInterpolator` to `ParameterMessageInterpolator` (`#493`, enforced by `HibernateConfigAuditTest#validationXmlDisablesElInterpolation`) to disable Unified EL evaluation as defense-in-depth. Because the related EL-injection CVEs (`CVE-2019-10219`, `CVE-2020-10693`, `CVE-2025-35036`) were already fixed upstream in Hibernate Validator `6.2.0.Final+` prior to the `v8.1.7` baseline, they remain excluded from the newly-resolved **98-CVE** count.

