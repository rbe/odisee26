---
id: H-2026-12-05-simplify-first-cut
title: Delete the XHTML DTDs and two text-matching tests, and read GITHUB_RUN_NUMBER
status: closed
adrs: []
skills: [r-develop, r-review, r-jvm]
roadmap: [W-19]
proposals: []
---

# Delete the XHTML DTDs and two text-matching tests, and read GITHUB_RUN_NUMBER

## Plan

`r-plan` was not invoked: the owner named each change after the simplification report of 2026-11-29 (W-19).

## Develop

Deleted the five XHTML DTD and entity files and `XmlHelper.CachedEntityResolver`; the parser forbids DOCTYPE. Deleted `BuildPipelineTest` and `ClientsSkillsDocsContractTest`, which matched build files and documents with fixed strings. `build.gradle.kts` reads `GITHUB_RUN_NUMBER` and no longer `ODISEE_BUILD_NUMBER`, so a CI build has the version `2.6.0-<run>`. `.editorconfig` no longer names `.dtd` and `.ent`. No new test: the change removes code and tests.

## Review

`make ids` and `make board-check` passed with `TOOLS=host`. `make editorconfig`, `format`, `lint`, `test`, `integration`, and `coverage` did not run: the cloud container has no Podman, no `editorconfig-checker`, and Maven Central answered HTTP 429. CI runs the six gates on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
