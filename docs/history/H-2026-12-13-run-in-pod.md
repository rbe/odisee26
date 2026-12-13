---
id: H-2026-12-13-run-in-pod
title: make run starts the local image in a pod
status: closed
adrs: []
skills: [r-develop, r-record]
roadmap: []
proposals: []
---

# make run starts the local image in a pod

## Plan

`r-plan` was not invoked. The owner reported that `make run` starts no pod. The `Makefile` had its own `run` and no `RUN_IMAGE`.

## Develop

The `Makefile` sets `RUN_IMAGE = 1` and drops its own `run`. `make run` starts `localhost/odisee26:local` in the pod `odisee26-pod` on `127.0.0.1:8448`. The old `stop` is now `stop-stack`. MinIO and Keycloak stay in `make stack`, because a pod member gets no command or environment of its own.

## Review

`make -n run` shows the pod. `TOOLS=host make gates` passed and skipped `make integration`, which CI runs. `make run` did not run, because the cloud session has no Podman.

## Release

The merge of the branch `claude/project-thread-liuxgr` into `master` ships this slice.
