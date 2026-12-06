---
id: H-2026-12-06-instruction-path-tests
title: Test the instruction and post-process code paths against LibreOffice
status: closed
adrs: [ADR-0002]
skills: [r-develop, r-review, r-jvm, r-project-setup]
roadmap: [W-23]
proposals: []
---

# Test the instruction and post-process code paths against LibreOffice

## Plan

`r-plan` was not invoked: the owner asked on 2026-12-06 for tests that show which code paths a request reaches (W-23).

## Develop

New class `InstructionPathsTest` sends one request for `texttable`, `bookmark`, `image`, `macro`, `autotext`, and `merge-with` with the delivered templates, and calls `getTextCursor`, `getInfo`, and `insertGraphicAtBookmark` on an open document. `PostProcessServiceTest` calls `processActions`. `OOoFieldCategoryTest` calls `toFqsen`. `make integration` now runs `test-java` and `test-office`, so CI runs `GenerationBasisTest` and the new class. The LibreOffice test image installs `Odisee.oxt`, and one test calls a macro of the Odisee Basic library. `insertGraphicAtBookmark` now calls `WriterGraphic.insertGraphicAtBookmark` and passes the document.

## Review

`make ids` and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
