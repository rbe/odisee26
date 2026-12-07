---
id: H-2026-12-07-document-rows
title: Document rows of the simplification report
status: closed
adrs: [ADR-0007]
skills: [r-develop, r-review, r-jvm, r-record, r-api-design]
roadmap: [W-36]
proposals: []
---

# Document rows of the simplification report

## Plan

`r-plan` was not invoked: the owner answered the document rows of the simplification report by number on 2026-12-07 (W-36).

## Develop

The publish and version rules stand in `docs/pipeline-rules.md`. `README.md` and the header of the `Makefile` link to that file. The Administrators Guide keeps the shape of a version and the name of the image. The header of the `Makefile` no longer restates the recipes of `make token`, `make pull`, `make run`, the test targets, `make stop`, `make rm`, and `make clean-images`. Its sentence on the 2 IntelliJ HTTP files now says that they send a bearer token. `README.md` names `make build` and no `./gradlew build` with `JAVA_HOME`. The guides link no longer to `git.odisee.de` and to the ClickOnce download, and name only LibreOffice as the office.

`OdiseeClientLocalTest` asked the service for `/` and for an unknown path before a change. CI recorded status 500 for `/` and status 404 for the unknown path, each with the error page of Tomcat. `UrlMappings.groovy` no longer maps `/` to a view. No view file exists. `/` now answers with status 404 and the same page as an unknown path. The mapping of `404` stays: CI showed that an unknown path gets an empty body without it. The mapping of `500` stays: no test can force an uncaught error from outside.

## Review

`make ids` and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
