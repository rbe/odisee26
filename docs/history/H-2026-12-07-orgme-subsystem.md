---
id: H-2026-12-07-orgme-subsystem
title: Odisee follows the OrgMe contract and accepts the OrgMe token file
status: closed
adrs: [ADR-0001, ADR-0003, ADR-0004, ADR-0006]
skills: [r-plan, r-develop, r-review, r-jvm, r-shell, r-security, r-privacy, r-ux-ui-design, r-api-design, r-observability, r-performance]
roadmap: [W-23, W-18]
proposals: [P-1]
---

# Odisee follows the OrgMe contract and accepts the OrgMe token file

## Plan

The rest of P-1; the owner asked on 2026-12-07 to build all of it. Chosen by the agent: `ORGME_SUBSYSTEM_DIR` is the `var` folder, not `ODISEE_HOME`, because `ODISEE_HOME` holds the program and `etc/odiinst`; the context path stays `/odisee`; 500 and 503 bodies have a fixed text.

## Develop

`ORGME_TOKEN_FILE` logs in as `orgme` beside OpenID Connect ([ADR-0003](../adr/ADR-0003.md)). `ORGME_SUBSYSTEM_DIR` holds the data, and Odisee listens on `127.0.0.1:8080` ([ADR-0004](../adr/ADR-0004.md)). `GET /health`, `GET /jobs/{id}` ([ADR-0006](../adr/ADR-0006.md)), the JSON error body ([ADR-0001](../adr/ADR-0001.md)), `shared/openapi.json`, and `make contract-check`. [W-38](../ROADMAP.md#w-38) records the HTML 404 of an unknown path.

## Review

No finding. `TOOLS=host make gates` passed with 257 tests; integration did not run (no Podman). `make contract-check` passed. No test started the whole application.

## Release

PR 105, merged on 2026-12-07. CI on the pull request passed.
