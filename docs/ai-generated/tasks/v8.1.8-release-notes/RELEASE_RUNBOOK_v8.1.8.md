# PercussionCMS v8.1.8 Release Runbook

Step-by-step release procedure for publishing **PercussionCMS `v8.1.8`** on **2026-12-04** and advancing `main` to **`8.1.9-SNAPSHOT`**, covering all Maven commands and GitHub Actions checks.

---

## Important Pre-Flight Notes

1. **No automated release GitHub Action exists in this repository.** The 4 active workflows are:
   - `.github/workflows/codeql.yml` — `CodeQL Advanced` (`push` to `main`, `pull_request`, schedule, `workflow_dispatch`)
   - `.github/workflows/dependency-submission.yml` — `Dependency Submission` (`push` to `main`, `workflow_dispatch`)
   - `.github/workflows/legacy-mysql-connector-check.yml` — `Legacy MySQL Connector Check` (`push` to `main`, relevant PR paths)
   - `.github/workflows/upstream-cve-watch.yml` — `Upstream CVE Watch (Java 8 LTS Forks)` (weekly Monday, `workflow_dispatch`, PRs touching `fork-manifest.json`)
2. **Merge PR #491 first:** `docs/490-v8.1.8-release-notes` contains the assembled `v8.1.8` release notes and CVE ledger (`docs/ai-generated/tasks/v8.1.8-release-notes/`). Merge it into `main` before running `release:prepare`.
3. **Existing Draft Release `v8.1.8`:** A draft release named `v8.1.8` already exists on GitHub (created 2026-11-13 with stale auto-generated notes and no assets). Update and publish this draft rather than creating a duplicate.
4. **Critical `checksum-maven-plugin` phase-ordering workaround:** In both `modules/perc-distribution-tree/pom.xml` and `deliverytiersuite/delivery-tier-suite/delivery-tier-distribution/pom.xml`, `checksum-maven-plugin` is declared **before** `maven-assembly-plugin` in the `package` phase:
   - `perc-distribution-tree.jar.sha256` is **not** generated at all.
   - `delivery-tier-distribution.jar.sha256` hashes the pre-assembly JAR, **not** the final assembled installer JAR.
   - **Always recompute both `.sha256` files** from the final assembled JARs in Phase 4 before uploading to GitHub Releases.
5. **Minor metadata items (optional pre-release or immediate follow-up PR):**
   - `<scm>` in root `pom.xml` still points to `intersoftdatalabs-in/percussioncms` instead of `intersoftdatalabs-in/percussioncms-java8` (safe for `release:prepare` / `release:perform` because `<localCheckout>true</localCheckout>` and `<pushChanges>false</pushChanges>` are configured in `maven-release-plugin`).
   - `README.md` status table still lists `8.1.7` / `August 2026`.
6. **`main` branch ruleset (`id: 20754537`):** Enforces PRs, linear history, and signed commits, with bypass enabled for Organization/Repository Admins. `maven-release-plugin` creates two linear commits locally; push directly with admin bypass (and optionally enable local GPG commit signing for `Verified` commit badges).

---

## Phase 1: Pre-Release PRs & GitHub Actions Gates

1. **Merge PR #491** (`docs(release): add v8.1.8 draft release notes and CVE summary (#490)`) into `main`.
2. *(Optional)* Merge a quick pre-release PR updating `<scm>` in `pom.xml` (`percussioncms` → `percussioncms-java8`) and the status table in `README.md` (`8.1.8` / `December 2026`).
3. **Trigger & verify all GitHub Actions on `main`:**

```powershell
# Trigger weekly upstream CVE watch on demand as a final release gate
gh workflow run "upstream-cve-watch.yml" --ref main

# Check runs on main — wait until CodeQL Advanced, Dependency Submission,
# Legacy MySQL Connector Check, and Upstream CVE Watch all show success
gh run list --branch main -L 10
```

---

## Phase 2: Local Environment & Workspace Verification

Confirm **~15 GB free disk space** (for `target/checkout` plus two ~1.2 GB installer JARs), `JAVA_HOME_8` pointing to JDK 8 (`1.8.0`), and `~/.m2/settings.xml` containing credentials for all 8 `github-intersoft-*` GitHub Packages servers (see `settings-template.xml`).

```powershell
# 1. Sync main and pull Git LFS assets (webservices, system, shindig-uber, webui)
git checkout main
git pull --ff-only origin main
git lfs pull

# 2. Confirm completely clean working tree (required by maven-release-plugin)
git status

# 3. Verify JDK 8
echo $env:JAVA_HOME_8
& "$env:JAVA_HOME_8\bin\java.exe" -version

# 4. Run local MySQL connector regression checks
python scripts/check-legacy-mysql-connector.py --self-test
python scripts/check-legacy-mysql-connector.py
```

*(Optional, for `Verified` commit signatures on `main`)*:

```powershell
git config --local commit.gpgsign true
```

---

## Phase 3: Maven Release (`8.1.8` → `8.1.9-SNAPSHOT`)

> **Parameter notes:**
> - Use `-Dtag=v8.1.8` (note `scripts/pre-release.sh` has `-DtagName=...`, which is ignored; `<tagNameFormat>v@{project.version}</tagNameFormat>` in `pom.xml` also sets `v8.1.8`).
> - Pass `-DbuildNumber=20261204 -DbuildId=1 -DversionString=RELEASE` inside `-Darguments` so `system/VersionControl/Version.properties` is filtered cleanly without manually editing it.
> - `<pushChanges>false</pushChanges>` in `pom.xml` keeps all commits and tags local until Phase 5.

### 3a. Dry Run First (Recommended)

**Git Bash (`./mvn-env.sh`):**

```bash
export BUILD_DATE=20261204
export BUILD_ID=1

./mvn-env.sh -B release:prepare \
  -DdryRun=true \
  -DreleaseVersion=8.1.8 \
  -DdevelopmentVersion=8.1.9-SNAPSHOT \
  -Dtag=v8.1.8 \
  -Darguments="-Dmaven.deploy.skip=true -DbuildNumber=${BUILD_DATE} -DbuildId=${BUILD_ID} -DversionString=RELEASE"
```

**Windows PowerShell (`mvn-env.bat`):**

```powershell
$BUILD_DATE = "20261204"
$BUILD_ID = "1"

.\mvn-env.bat -B release:prepare `
  "-DdryRun=true" `
  "-DreleaseVersion=8.1.8" `
  "-DdevelopmentVersion=8.1.9-SNAPSHOT" `
  "-Dtag=v8.1.8" `
  "-Darguments=-Dmaven.deploy.skip=true -DbuildNumber=$BUILD_DATE -DbuildId=$BUILD_ID -DversionString=RELEASE"
```

After the dry run succeeds, clean up dry-run files (`pom.xml.tag`, `pom.xml.next`, `release.properties`):

```powershell
.\mvn-env.bat release:clean
git status
```

### 3b. Run Real `release:prepare`

Updates all reactor POMs to `8.1.8`, runs `clean verify` (including `enforce-banned-eol-dependencies`, Spotless, and unit tests), commits `[maven-release-plugin] prepare release v8.1.8`, tags `v8.1.8`, bumps all reactor POMs to `8.1.9-SNAPSHOT`, and commits `[maven-release-plugin] prepare for next development iteration`.

**Git Bash:**

```bash
./mvn-env.sh -B release:prepare \
  -DreleaseVersion=8.1.8 \
  -DdevelopmentVersion=8.1.9-SNAPSHOT \
  -Dtag=v8.1.8 \
  -Darguments="-Dmaven.deploy.skip=true -DbuildNumber=${BUILD_DATE} -DbuildId=${BUILD_ID} -DversionString=RELEASE"
```

**Windows PowerShell:**

```powershell
.\mvn-env.bat -B release:prepare `
  "-DreleaseVersion=8.1.8" `
  "-DdevelopmentVersion=8.1.9-SNAPSHOT" `
  "-Dtag=v8.1.8" `
  "-Darguments=-Dmaven.deploy.skip=true -DbuildNumber=$BUILD_DATE -DbuildId=$BUILD_ID -DversionString=RELEASE"
```

### 3c. Verify Local Commits & Tag

```powershell
git log -n 3 --oneline --decorate
# Expected:
#   <sha2> (HEAD -> main) [maven-release-plugin] prepare for next development iteration
#   <sha1> (tag: v8.1.8)  [maven-release-plugin] prepare release v8.1.8
#   <prev> ...

# Verify HEAD is 8.1.9-SNAPSHOT and tag v8.1.8 is 8.1.8
Select-String -Path pom.xml -Pattern "<version>8\.1\." | Select-Object -First 3
git show v8.1.8:pom.xml | Select-String -Pattern "<version>8\.1\." | Select-Object -First 3
```

*(Non-reactor POMs excluded from root `<modules>`—such as `modules/DesktopContentExplorer/pom.xml`, `modules/perc-qa-automation/pom.xml`, and `modules/CMLight-Main-cactus-tests/pom.xml`—are intentionally untouched by `maven-release-plugin`.)*

### 3d. Run `release:perform` (Build Clean `v8.1.8` Distribution Artifacts)

Clones tag `v8.1.8` locally into `target/checkout` (`<localCheckout>true</localCheckout>`) and builds the clean `8.1.8` release artifacts (skipping Maven repo deploy via `-Dmaven.deploy.skip=true`).

*(Optional: append `-DskipTests=true` inside `-Darguments` if you do not want to re-run unit tests that just passed in `release:prepare`.)*

**Git Bash:**

```bash
./mvn-env.sh -B release:perform \
  -Darguments="-Dmaven.deploy.skip=true -DbuildNumber=${BUILD_DATE} -DbuildId=${BUILD_ID} -DversionString=RELEASE"
```

**Windows PowerShell:**

```powershell
.\mvn-env.bat -B release:perform `
  "-Darguments=-Dmaven.deploy.skip=true -DbuildNumber=$BUILD_DATE -DbuildId=$BUILD_ID -DversionString=RELEASE"
```

---

## Phase 4: Verify Artifacts & Generate Accurate SHA-256 Checksums

Release artifacts are produced in `target/checkout/`:
- **CMS installer:** `target/checkout/modules/perc-distribution-tree/target/perc-distribution-tree.jar`
- **DTS installer:** `target/checkout/deliverytiersuite/delivery-tier-suite/delivery-tier-distribution/target/delivery-tier-distribution.jar`

### 4a. Verify `Version.properties` Inside the Built Installer

```powershell
python -c "import zipfile; z=zipfile.ZipFile('target/checkout/modules/perc-distribution-tree/target/perc-distribution-tree.jar'); print(z.read('distribution/Version.properties').decode())"
```

Confirm: `versionString=RELEASE`, `majorVersion=8`, `minorVersion=1`, `microVersion=8`, `buildNumber=20261204`, `buildId=1`, `displayVersion=8.1.8`.

### 4b. Verify No Legacy MySQL Connectors Are Bundled

```powershell
python -c "import zipfile; [print(p, [n for n in zipfile.ZipFile(p).namelist() if 'mysql-connector-java-5' in n.lower() or 'mm.mysql' in n.lower()]) for p in ['target/checkout/modules/perc-distribution-tree/target/perc-distribution-tree.jar','target/checkout/deliverytiersuite/delivery-tier-suite/delivery-tier-distribution/target/delivery-tier-distribution.jar']]"
```

Both lists must be `[]`.

### 4c. Recompute Accurate `.sha256` Checksum Files

**Windows PowerShell:**

```powershell
$cmsJar = "target\checkout\modules\perc-distribution-tree\target\perc-distribution-tree.jar"
$dtsJar = "target\checkout\deliverytiersuite\delivery-tier-suite\delivery-tier-distribution\target\delivery-tier-distribution.jar"

$cmsHash = ((certutil -hashfile $cmsJar SHA256)[1] -replace '\s','').ToLower()
$dtsHash = ((certutil -hashfile $dtsJar SHA256)[1] -replace '\s','').ToLower()

[System.IO.File]::WriteAllText("$cmsJar.sha256", $cmsHash)
[System.IO.File]::WriteAllText("$dtsJar.sha256", $dtsHash)

Write-Output "CMS SHA-256: $cmsHash"
Write-Output "DTS SHA-256: $dtsHash"
```

**Git Bash:**

```bash
CMS_JAR="target/checkout/modules/perc-distribution-tree/target/perc-distribution-tree.jar"
DTS_JAR="target/checkout/deliverytiersuite/delivery-tier-suite/delivery-tier-distribution/target/delivery-tier-distribution.jar"

sha256sum "$CMS_JAR" | awk '{printf "%s", $1}' > "${CMS_JAR}.sha256"
sha256sum "$DTS_JAR" | awk '{printf "%s", $1}' > "${DTS_JAR}.sha256"
cat "${CMS_JAR}.sha256"; echo
cat "${DTS_JAR}.sha256"; echo
```

---

## Phase 5: Push Git History & Tag + Monitor GitHub Actions

```powershell
# Push main (now at 8.1.9-SNAPSHOT) and tag v8.1.8
git push origin main
git push origin v8.1.8
```

Monitor the 3 GitHub Actions triggered automatically on `main` (at `8.1.9-SNAPSHOT`):

```powershell
gh run list --branch main -L 6
```

Wait for all 3 to complete with `success`:
1. **CodeQL Advanced** (~17 min)
2. **Dependency Submission** (~10 min) — updates GitHub's Dependency Graph to `8.1.9-SNAPSHOT`
3. **Legacy MySQL Connector Check** (~1 min)

---

## Phase 6: Update & Publish GitHub Release `v8.1.8`

Upload the 4 release artifacts to the existing `v8.1.8` draft release, replace the body with `RELEASE_NOTES_v8.1.8_GITHUB_BODY.md`, and publish it as `Latest`:

```powershell
# 1. Upload the 4 release assets (--clobber overwrites if retrying)
gh release upload v8.1.8 `
  "target\checkout\modules\perc-distribution-tree\target\perc-distribution-tree.jar" `
  "target\checkout\modules\perc-distribution-tree\target\perc-distribution-tree.jar.sha256" `
  "target\checkout\deliverytiersuite\delivery-tier-suite\delivery-tier-distribution\target\delivery-tier-distribution.jar" `
  "target\checkout\deliverytiersuite\delivery-tier-suite\delivery-tier-distribution\target\delivery-tier-distribution.jar.sha256" `
  --clobber

# 2. Update release notes body and publish as Latest
gh release edit v8.1.8 `
  --title "v8.1.8" `
  --notes-file "docs/ai-generated/tasks/v8.1.8-release-notes/RELEASE_NOTES_v8.1.8_GITHUB_BODY.md" `
  --draft=false `
  --latest

# 3. Verify published release metadata and asset SHA-256 digests
gh release view v8.1.8 --json tagName,name,isDraft,isLatest,publishedAt,assets
```

Confirm that GitHub's reported `digest` for `perc-distribution-tree.jar` and `delivery-tier-distribution.jar` matches the hashes computed in Phase 4c.

---

## Phase 7: Post-Release Cleanup & Verification

```powershell
# Clean Maven release state files and the large target/checkout directory
.\mvn-env.bat release:clean
Remove-Item -Recurse -Force target\checkout

# Verify main is clean, synced, and on 8.1.9-SNAPSHOT
git status -sb
git log -n 3 --oneline --decorate
Select-String -Path pom.xml -Pattern "<version>8\.1\." | Select-Object -First 3
```

Follow-up housekeeping PRs (if not done before release):
- Update `README.md` status table to `8.1.8` / `December 2026`.
- Update `<scm>` in root `pom.xml` to `intersoftdatalabs-in/percussioncms-java8`.
- Fix `checksum-maven-plugin` execution order (or move to `verify` phase) in `perc-distribution-tree/pom.xml` and `delivery-tier-distribution/pom.xml` so future `8.1.9` builds hash the assembled installer JARs automatically.

---

## Rollback Cheat Sheet (Before `git push` Only)

If anything fails during `release:prepare` or `release:perform` before pushing:

```powershell
.\mvn-env.bat release:rollback
git tag -d v8.1.8
.\mvn-env.bat release:clean
```

