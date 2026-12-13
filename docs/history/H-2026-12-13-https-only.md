---
id: H-2026-12-13-https-only
title: The odisee image serves HTTPS only
status: closed
adrs: []
skills: [r-develop, r-shell, r-record]
roadmap: []
proposals: []
---

# The odisee image serves HTTPS only

## Plan

`r-plan` was not invoked. On 13 December 2026 the owner ruled that a container serves HTTPS only.

## Develop

`entrypoint.sh` sets `SERVER_PORT` to `PORT` (8443) and enables TLS. Without `SERVER_SSL_KEY_STORE`, it writes a self-signed keystore to `var/tls` and replaces it after 800 days. Under OrgMe, `ORGME_SUBSYSTEM_DIR` keeps plain HTTP, as [ADR-0004](../adr/ADR-0004.md) says. `make run` and `make stack` bind `127.0.0.1:8448`.

## Review

The function of `entrypoint.sh`, run on the host with the built JAR, served TLS on its port. Plain HTTP got 400. The image was not built, because the cloud session has no Podman.

## Release

The merge of the branch `claude/project-thread-liuxgr` into `master` ships this slice.
