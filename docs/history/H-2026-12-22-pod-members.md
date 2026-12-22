---
id: H-2026-12-22-pod-members
title: MinIO and Keycloak run in the pod of make run
status: closed
adrs: [ADR-0004, ADR-0007]
skills: [r-develop, r-shell, r-security, r-review, r-record]
roadmap: []
proposals: []
---

# MinIO and Keycloak run in the pod of make run

## Plan

`r-plan` was not invoked: the owner chose the pod on a decision card on 2026-12-22.

## Develop

`make run` starts MinIO and Keycloak as members of `odisee26-pod`. Four volumes keep the data. `make bucket` is new. `make stack`, `make stop-stack`, `compose.yaml`, and their Gradle tasks are gone. `gradle/pod-images.properties` names both images. No test: this is Make and Podman.

## Review

`TOOLS=host make gates` passed. Integration did not run; CI runs it. A real pod in the cloud issued a token, stored a document in MinIO, and kept users after a second `make run`. security: ports 8080, 9000, and 9001 did not answer on the host or on the pod address. Not run: macOS, and Gradle in the tool image.

## Release

One pull request on `claude/project-thread-4ocdh8`.
