---
id: H-2026-12-06-batch-2-duplicates
title: Apply the owner's answers to batch 2, the duplicates
status: closed
adrs: [ADR-0001, ADR-0002, ADR-0004]
skills: [r-develop, r-review, r-jvm, r-project-setup]
roadmap: [W-24]
proposals: []
---

# Apply the owner's answers to batch 2, the duplicates

## Plan

`r-plan` was not invoked: the owner answered 11 numbered questions on 2026-12-06 (W-24).

## Develop

The Java client build stages `request.xsd` of the webservice for xjc, and the copy is gone. Five VB.NET images and four IntelliJ HTTP files are gone. `OdiseeClientLocalTest` and `JsonRequestTest.php` use the two sample requests with three requests each. The merge sample now has the v2 `post-process` shape. The zip holds the six license texts under `licenses/`. `BucketFile.save` and `CallbackAllowList.add` are gone, so `odictl` is the only writer. Gradle reads the MinIO and Keycloak tags from `compose.yaml`. The service image installs `Odisee.oxt`.

## Review

`make test-php`, `make ids`, and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
