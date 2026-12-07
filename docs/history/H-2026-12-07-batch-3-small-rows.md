---
id: H-2026-12-07-batch-3-small-rows
title: Batch 3, rows 14, 6, and 3 of the service rows
status: closed
adrs: [ADR-0001, ADR-0005]
skills: [r-develop, r-review, r-jvm, r-record]
roadmap: [W-27, W-28, W-29, W-30, W-31, W-32]
proposals: []
---

# Batch 3, rows 14, 6, and 3 of the service rows

## Plan

`r-plan` was not invoked: the owner answered the 17 service rows of the simplification report by number on 2026-12-07 (W-32). The rows that he moved to later are [W-27](../ROADMAP.md#w-27) to [W-31](../ROADMAP.md#w-31).

## Develop

Row 14: `OdiseeJaxbHelper` keeps one `JAXBContext` per package. Row 6: `RequestService.refreshPool` asks `OdiinstReloader.changed` first and reads `etc/odiinst` only when the time stamp or the size differs, or when the time stamp is younger than 2 seconds. Row 3: `Compression.readLimited` returns a body without gzip as read, and `RequestSchema.validate` validates a document in the v2 namespace without a copy. Each row has tests.

## Review

`make ids` and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
