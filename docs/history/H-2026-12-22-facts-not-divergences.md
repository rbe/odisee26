---
id: H-2026-12-22-facts-not-divergences
title: Allowed cases are facts, not divergences
status: closed
adrs: []
skills: [r-develop, r-github-pipeline, r-review, r-record]
roadmap: []
proposals: []
---

# Allowed cases are facts, not divergences

## Plan

`r-plan` was not invoked: the owner chose this on a decision card on 2026-12-22. A case that the shared rules allow is a fact of the project.

## Develop

`docs/pipeline-rules.md` names the operator targets under "This repository". The other two divergences stay. No test: no behaviour changed.

## Review

`TOOLS=host make gates` passed, without integration, which CI runs.

## Release

One pull request on `claude/project-thread-4ocdh8`.
