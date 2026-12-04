# PercussionCMS v8.1.8 Release Notes

Draft release notes package for **PercussionCMS v8.1.8** (`v8.1.7..HEAD` on `main`: 235 first-parent commits since tag `v8.1.7`, 258 from `bc6048110..9789b45e1`).

## Files

|                                      File                                      |                                                                     Purpose                                                                      |
|--------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------|
| [RELEASE_NOTES_v8.1.8_GITHUB_BODY.md](RELEASE_NOTES_v8.1.8_GITHUB_BODY.md)     | Concise, release-ready markdown for the GitHub `v8.1.8` Release body                                                                             |
| [RELEASE_NOTES_v8.1.8_DETAILED.md](RELEASE_NOTES_v8.1.8_DETAILED.md)           | Full internal release notes with improvements, grouped bug fixes, security/CVE breakdown, verified dependency table, and operator notes          |
| [CVE_SUMMARY_v8.1.8.md](CVE_SUMMARY_v8.1.8.md)                                 | Complete ledger of all 98 unique CVEs newly addressed (65 LTS backports, 12 direct upgrades, 8 removed EOL dependencies, 13 runtime mitigations) |
| [RELEASE_NOTES_v8.1.8_EOL_JAVA8_LTS.md](RELEASE_NOTES_v8.1.8_EOL_JAVA8_LTS.md) | Source component draft for Waves 1–3 Java 8 LTS EOL backports and removals                                                                       |
| [RELEASE_NOTES_v8.1.8_MYSQL_DRIVER.md](RELEASE_NOTES_v8.1.8_MYSQL_DRIVER.md)   | Source component draft for MySQL Connector/J 8.4.0 upgrade and legacy driver purge                                                               |
| [RELEASE_RUNBOOK_v8.1.8.md](RELEASE_RUNBOOK_v8.1.8.md)                         | Step-by-step release runbook (Maven release, GitHub Actions, checksums, and GitHub Release publication)                                          |

## Next Steps

1. Review the drafts above.
2. Once approved, update the existing `v8.1.8` GitHub draft release (`gh release edit v8.1.8 -F docs/ai-generated/tasks/v8.1.8-release-notes/RELEASE_NOTES_v8.1.8_GITHUB_BODY.md`).

