---
id: H-2026-12-25-demo-data
title: make demo-data copies two invoice templates
status: open
adrs: [ADR-0004]
skills: [r-plan, r-record, r-develop, r-shell, r-review]
roadmap: []
proposals: []
---

# make demo-data copies two invoice templates

## Plan

On 2026-12-25 the owner asked for test data for ernaehrung, dashboard, erechnung, and odisee26, after the test data of OrgMe worked.

## Develop

shell: the language skill. `demo-data.sh` copies two Writer templates that use the field names of OrgMe. It runs on the host with POSIX tools and starts no container.

## Review

The image filled both templates for OrgMe, one with 40 lines on three pages. security, privacy: invented data, and a folder without the marker stays unchanged. performance: under one second. ux-ui-design, api-design: no screen and no route. observability: one line for each run. Not run: the pod on the Mac.
