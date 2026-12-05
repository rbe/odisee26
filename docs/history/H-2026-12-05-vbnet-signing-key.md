---
id: H-2026-12-05-vbnet-signing-key
title: Delete the expired signing key of the VB.NET client
status: closed
adrs: []
skills: [r-develop, r-review]
roadmap: [W-20]
proposals: []
---

# Delete the expired signing key of the VB.NET client

## Plan

`r-plan` was not invoked: the owner chose the deletion on 2026-12-05 (W-20).

## Develop

Deleted `clients/client-vbnet/src/vb/OdiseeClient/Odisee_TemporaryKey.pfx`. Its certificate expired on 2013-10-16. `Odisee.vbproj` no longer names the key file or its thumbprint, and `SignManifests` is `false`. Deleted the two ClickOnce files under `publish/`, which that key signed. No test: this build does not compile the VB.NET client.

## Review

`make ids` and `make board-check` passed with `TOOLS=host`. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request. Nobody built the project in Visual Studio.

## Release

One pull request on `claude/project-thread-dwx5e2`.
