---
id: H-2026-12-06-batch-1-removals
title: Apply the owner's answers to batch 1 of the simplification report
status: closed
adrs: [ADR-0004]
skills: [r-develop, r-review, r-jvm, r-shell, r-project-setup]
roadmap: [W-22]
proposals: []
---

# Apply the owner's answers to batch 1 of the simplification report

## Plan

`r-plan` was not invoked: the owner answered each item on 2026-12-06 (W-22). The owner keeps `OfficeDocument`, `bin/odidev`, and the three clients as source.

## Develop

Removed classes, methods, constants, images, `odiinst.4` to `odiinst.32`, `gradlew.bat`, the actuator dependency, and the unused functions and options of `odilib` and `odictl`. `make user` runs `odictl user` inside the `odisee` container. `odilib` no longer switches to Homebrew bash. `odictl` locks with `flock` only. [ADR-0004](../adr/ADR-0004.md) states this. New target `make test-php`. The zip holds the three client source folders. `OdiseeClientLocalTest` posts the request files of `HelloOdisee.ott` and `SectionTest.ott`.

## Review

`bash -n`, `TOOLS=host make test-php`, `make ids`, and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
