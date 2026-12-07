---
id: H-2026-12-07-intellij-http-files
title: The IntelliJ HTTP files are deleted
status: closed
adrs: []
skills: [r-develop, r-review, r-record]
roadmap: [W-37]
proposals: []
---

# The IntelliJ HTTP files are deleted

## Plan

`r-plan` was not invoked: the owner decided on 2026-12-07 to delete all IntelliJ HTTP files (W-37).

## Develop

`Odisee_Test.http` and `Odisee_Test_json.http` in `webservice/src/test/resources/intellij/` are deleted. The header of the `Makefile` loses its sentence on these files. A search found no other reference: no build file, no test, and no document names the files or the directory.

## Review

`make ids` and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
