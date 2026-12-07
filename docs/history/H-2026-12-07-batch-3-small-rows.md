---
id: H-2026-12-07-batch-3-small-rows
title: Batch 3, the rows that the owner answered with do
status: closed
adrs: [ADR-0001, ADR-0002, ADR-0005, ADR-0006, ADR-0007]
skills: [r-develop, r-review, r-jvm, r-record, r-security]
roadmap: [W-27, W-28, W-29, W-30, W-31, W-32]
proposals: []
---

# Batch 3, the rows that the owner answered with do

## Plan

`r-plan` was not invoked: the owner answered the 17 service rows of the simplification report by number on 2026-12-07 (W-32). The rows that he moved to later are [W-27](../ROADMAP.md#w-27) to [W-31](../ROADMAP.md#w-31).

## Develop

Row 14: `OdiseeJaxbHelper` keeps one `JAXBContext` per package. Row 6: `RequestService.refreshPool` asks `OdiinstReloader.changed` first and reads `etc/odiinst` only when the time stamp or the size differs, or when the time stamp is younger than 2 seconds. Row 3: `Compression.readLimited` returns a body without gzip as read, and `RequestSchema.validate` validates a document in the v2 namespace without a copy. Row 1: `OdiseeXmlCategory.toDocument` takes the parsed request, and the request XML is a file only where the request folder stays. Row 12: a timer puts dropped office slots back. Row 16: `PublicAddress` is the one address rule. Row 17: the LibreOffice test image is built from the stage `office` of the service image. Row 9: `WriterContainers` and a direct cell access cut the calls per table cell. Each row has tests, row 17 is proven by the office tests.

## Review

`make ids` and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
