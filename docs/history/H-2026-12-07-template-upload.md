---
id: H-2026-12-07-template-upload
title: A user uploads a template, and odictl imports a directory of templates
status: closed
adrs: [ADR-0004]
skills: [r-plan, r-develop, r-jvm, r-shell, r-security, r-privacy, r-ux-ui-design, r-api-design, r-observability, r-performance]
roadmap: [W-23]
proposals: [P-1]
---

# A user uploads a template, and odictl imports a directory of templates

## Plan

Template upload part of P-1. The owner chose on 2026-12-07: a template arrives by upload, `odictl` may import a directory, and an upload of an existing name adds the next revision. Chosen by the agent: `POST /template/{name}` with the file as body, 201 with the catalog JSON, 422 for a file that is not an ODF template, 413 over 10 MiB.

## Develop

`TemplateUpload` stores the file as `template/{name}/rev/{N}.{ext}` and never replaces a file. `odictl templates USER DIRECTORY` copies files whose name is new. [ADR-0004](../adr/ADR-0004.md) states both. `TemplateUploadTest` has 7 tests.

## Review

Finding fixed: a zip without `content.xml` became the newest revision. `TOOLS=host make gates` passed; integration did not run (no Podman).

## Release

PR 105, merged on 2026-12-07. CI on the pull request passed.
