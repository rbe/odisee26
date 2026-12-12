---
id: H-2026-12-11-image-only-delivery
title: The container image is the only delivery, and Gradle comes from RalfSkills
status: started
adrs: [ADR-0007]
skills: [r-jvm, r-github-pipeline, r-record]
roadmap: []
proposals: []
---

# The container image is the only delivery, and Gradle comes from RalfSkills

## Plan

`r-plan` was not invoked: the owner decided on 2026-12-11 that Odisee delivers a container image only, built from tested artifacts, and that `jvm.mk` of RalfSkills runs Gradle in Podman.

## Develop

The pin of RalfSkills moved from v0.33.2 to commit d6b3a1e (v0.34.0). The Makefile uses `GRADLE` and `GRADLE_PODMAN` of `jvm.mk`. The Release block, `publish-github`, and the zip are gone. `packageDistribution` is deleted from `build.gradle.kts`. `make build` runs `:webservice:bootJar :oxt:buildExtension`. `make docs` runs `:documentation:asciidoctor` and copies the HTML into `build/docs`, and `ci.yml` has the Docs blocks of the template. README, the administrators guide, [ADR-0007](../adr/ADR-0007.md), the glossary, and `docs/pipeline-rules.md` describe the image and the `make install` launcher.

## Review

Not invoked yet.

## Release

Not invoked yet.
