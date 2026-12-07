---
id: H-2026-12-07-build-rows
title: Build rows of the simplification report, batch 4
status: closed
adrs: []
skills: [r-develop, r-review, r-jvm, r-shell, r-record, r-security]
roadmap: [W-34]
proposals: []
---

# Build rows of the simplification report, batch 4

## Plan

`r-plan` was not invoked: the owner answered the build rows of the simplification report by number on 2026-12-07 (W-34). Rows 5 and 6, the Gradle tool image, go to the RalfSkills project. Row 7: `ensure-podman` writes `containers.conf` only in CI and only if the file is missing.

## Develop

`gradle/libs.versions.toml` names the version of each library, build plugin, and lint tool. Before, pdfbox stood in 2 build files, junit in 2, and the JaCoCo version twice in `build.gradle.kts`. `gradle.properties` still names the Grails and the LibreOffice version.

`startAndWait` in `webservice/build.gradle.kts` builds the shell script of `startLibreOffice`, `startMinio`, and `startStack`: start, ask the ready check once per second, print the diagnosis, fail. The ready check of `startLibreOffice` is the same text as before. `startStack` without curl now asks the three URLs with python3. Before, it accepted three open ports.

The `Makefile` names no Gradle task of an integration-test source set. No project has such a source set. `make pull` and `make run` read `IMAGE`. The Administrators Guide names the MinIO and the Keycloak image without a tag, and names `compose.yaml` as the place of the tag.

## Review

`make ids` and `make board-check` passed. The three start scripts ran in the cloud container with a stand-in for `podman`: each ends with 0 when the ready check passes and with 1 when it does not. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request. `make stack` runs only on the Mac of the owner.

## Release

One pull request on `claude/project-thread-dwx5e2`.
