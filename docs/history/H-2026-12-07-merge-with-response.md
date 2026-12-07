---
id: H-2026-12-07-merge-with-response
title: A request with merge-with returns the merged PDF
status: closed
adrs: [ADR-0001, ADR-0002]
skills: [r-develop, r-review, r-jvm]
roadmap: [W-26]
proposals: []
---

# A request with merge-with returns the merged PDF

## Plan

`r-plan` was not invoked: the owner decided on 2026-12-07 that `merge-with` returns the merged PDF, as it did in the past (W-26).

## Develop

`OdiseeService` adds the generated document to the list first and runs the request post-processing after it. Before, the merged PDF stood before the generated one, and `DocumentController` and `JobService` return the last document. `InstructionPathsTest` proves the order of the list. `OdiseeClientLocalTest` proves the page count of the HTTP response. The Users Guide states the rule.

## Review

`make ids` and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
