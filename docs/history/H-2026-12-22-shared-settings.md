---
id: H-2026-12-22-shared-settings
title: The Makefile uses the settings of RalfSkills v0.44.0
status: closed
adrs: []
skills: [r-develop, r-github-pipeline, r-review, r-record]
roadmap: []
proposals: []
---

# The Makefile uses the settings of RalfSkills v0.44.0

## Plan

`r-plan` was not invoked: the owner chose the settings in the discussion of the divergences on 2026-12-22.

## Develop

The Makefile uses `GRADLE_COVERAGE` and `-PtestChanged` in place of its own copies. Lines without effect are gone. `.editorconfig` follows the template. `docs/pipeline-rules.md` lists no divergence. `make contract-check` needs no token, because `rbe/orgme-contract` is public.

## Review

`make setup`, `make build`, and `make gates` passed with `TOOLS=host`. CI runs `make integration`

## Release

One pull request on `claude/project-thread-4ocdh8`.
