# ai-shared-release Module

The `ai-shared-release` module holds the AI tools (skills, prompts, instructions, and future plugins) that are **shipped with Percussion CMS** to operators and end users. The contents of `src/main/resources/` are staged into the CMS install at build time by `modules/perc-distribution-tree`.

## Install Layout

- `<InstallDir>/sys_resources/ai-tools/` — shipped with the product; **replaced on every upgrade**.
- `<InstallDir>/rx_resources/ai-tools/` — created empty by the installer; **preserved on upgrade** for operator overrides and custom skills.

An agent reading skills from a deployed CMS should check `rx_resources/ai-tools/` first and fall back to `sys_resources/ai-tools/`.

## Shipped Skills

- `skills/percussioncms-content/` — Inspect, update, approve, and publish pages, metadata/SEO, Additional Code, widget fields, and shared assets via `/Rhythmyx/rest`.

