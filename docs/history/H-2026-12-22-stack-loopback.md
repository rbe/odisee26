---
id: H-2026-12-22-stack-loopback
title: MinIO and Keycloak of make stack listen on 127.0.0.1 only
status: open
adrs: []
skills: [r-develop, r-security, r-review, r-record]
roadmap: []
proposals: []
---

# MinIO and Keycloak of make stack listen on 127.0.0.1 only

## Plan

`r-plan` was not invoked, because this is a defect. The compose file published 9000, 9001, and 8180 on every address of the host, and the passwords stand in this repository. The owner chose on 2026-12-22 to close these ports first. After that, the pod of `make run` replaces the compose stack.

## Develop

`compose.yaml` binds the three ports to 127.0.0.1, as it already did for 8448. The administrators guide names the addresses. No test: the next change deletes the compose file.

## Review

`TOOLS=host make gates` passed: editorconfig, format, lint, test, and coverage. Integration did not run, because `TOOLS=host` starts no container; CI runs it. security: the three listeners are on 127.0.0.1 now. The compose stack was not started, because the cloud cannot pull the Keycloak image.

## Release

One pull request on `claude/project-thread-4ocdh8`. The merge into `master` ships this slice.
