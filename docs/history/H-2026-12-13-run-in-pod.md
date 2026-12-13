---
id: H-2026-12-13-run-in-pod
title: make run starts the local image in a pod
status: started
adrs: []
skills: [r-develop, r-record]
roadmap: []
proposals: []
---

# make run starts the local image in a pod

## Plan

`r-plan` was not invoked. On 13 December 2026 the owner reported that `make run` starts no pod. The `Makefile` defined its own `run`, which ran a published image by `VERSION` with `podman run -it`. It did not set `RUN_IMAGE`, so the pod `run` of `container.mk` was off. `r-github-pipeline` says that `make run` of a web image starts a pod.

## Develop

The `Makefile` sets `RUN_IMAGE = 1` and drops its own `run`. `make run` now builds `localhost/odisee26:local` and starts it in the pod `odisee26-pod` on `127.0.0.1:8448`. `make stop` of `container.mk` removes that pod. The old `stop`, which stops the test containers and the compose project, is now `stop-stack`. `make pull` stays. MinIO and Keycloak stay in `make stack`, because `POD_MEMBERS_CMD` cannot pass a command or an environment to one member. The change has only the `Makefile` and documents, so it has no unit test.

## Review

`make -n run` prints `podman pod create --name "odisee26-pod" -p "127.0.0.1:8448:8080"` and the run of `localhost/odisee26:local` in that pod. `TOOLS=host make gates` passed in a cloud session on 13 December 2026, and it skipped `make integration`, which CI runs. `make run` itself did not run there, because that session has no Podman.

## Release

Not invoked yet.
