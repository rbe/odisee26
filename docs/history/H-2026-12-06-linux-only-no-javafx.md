---
id: H-2026-12-06-linux-only-no-javafx
title: Remove the JavaFX client and the code for other operating systems
status: closed
adrs: []
skills: [r-develop, r-review, r-jvm, r-shell]
roadmap: [W-21]
proposals: []
---

# Remove the JavaFX client and the code for other operating systems

## Plan

`r-plan` was not invoked: the owner chose both removals on 2026-12-06 (W-21). The owner keeps the package `org.odisee.ooo.process`. The switch to Homebrew bash, the lock without `flock`, and `make user` wait for an answer of the owner.

## Develop

Deleted `clients/client-javafx` and its lines in `settings.gradle.kts`, `Makefile`, `ci.yml`, the Users Guide, and `docs/pipeline-rules.md`. `odilib` and `odiwatchdog` lost the branches for Darwin, FreeBSD, SunOS, Solaris, and OpenOffice. `org.odisee.ooo.process` is Linux-only: `OsHelper` is deleted, and `OfficeProcess` starts `./soffice` in `/usr/lib/libreoffice/program`. Before, it built the name `./sofficesoffice`. No test: no code calls the package.

## Review

`bash -n`, `make ids`, and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
