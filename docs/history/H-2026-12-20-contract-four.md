---
id: H-2026-12-20-contract-four
title: Contract version 4 of rbe/orgme-contract
status: closed
adrs: [ADR-0006]
skills: [r-develop, r-jvm, r-record]
roadmap: []
proposals: []
---

# Contract version 4 of rbe/orgme-contract

## Plan

`r-plan` was not invoked, because this is a defect. On 2026-12-20 OrgMe showed that Odisee follows contract 3 and OrgMe expects contract 4. OrgMe pins `@rbe/orgme-contract` v0.7.0, whose `CONTRACT_VERSION` is 4. Version 4 only moves `emailtodisk` to port 8447 in rule 8, so Odisee needs no other change.

## Develop

`SubsystemHealth.CONTRACT` is 4, so `GET /health` names contract 4. `shared/openapi.json` names contract version 4 in its description and as the `const` of `Health.contract`. `make contract-check` installs `@rbe/orgme-contract` at `CONTRACT_REF` v0.7.0, not v0.2.0. `SubsystemContractTest` expects contract 4.

## Review

`TOOLS=host make gates` passed: editorconfig, format, lint, test, and coverage. Integration was not run, because `TOOLS=host` starts no container. The check of orgme-contract v0.7.0 found no finding in `shared/openapi.json`. CI passed on PR 142.

## Release

The merge of the branch `claude/project-thread-bwrqlx` into `master` ships this slice.
