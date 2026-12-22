---
id: H-2026-12-22-path-variable-routes
title: The routes with a path variable answer again
status: closed
adrs: [ADR-0001]
skills: [r-develop, r-jvm, r-review, r-record]
roadmap: []
proposals: []
---

# The routes with a path variable answer again

## Plan

`r-plan` was not invoked, because this is a defect. The test of the new pod uploaded a template and got HTTP 404 for `POST /template/{name}`. The routes `/template/{name}`, `/jobs/{id}`, and `/document/jobs/{id}` stood in single quotes, so Grails saw no path variable.

## Develop

`UrlMappings` writes the four routes in double quotes. `UrlMappingsTest` asks each route for its action and its variable. It failed before the change and passes now.

## Review

`TOOLS=host make gates` passed. Integration did not run; CI runs it. In the running pod, the upload answered 201, and both job routes answered 200.

## Release

The pull request of [H-2026-12-22-pod-members](H-2026-12-22-pod-members.md) ships this slice.
