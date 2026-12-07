---
id: H-2026-12-07-orgme-subsystem
title: Odisee follows the OrgMe contract and accepts the OrgMe token file
status: started
adrs: [ADR-0001, ADR-0003, ADR-0004, ADR-0006]
skills: [r-plan, r-develop, r-review, r-jvm, r-shell, r-security, r-privacy, r-ux-ui-design, r-api-design, r-observability, r-performance]
roadmap: [W-24, W-18]
proposals: [P-1]
---

# Odisee follows the OrgMe contract and accepts the OrgMe token file

## Plan

This slice is the rest of [P-1](../proposals/P-1.md), after the template upload of [H-2026-12-07-template-upload](H-2026-12-07-template-upload.md). The owner asked on 2026-12-07 to build all of [P-1](../proposals/P-1.md). [P-1](../proposals/P-1.md) holds the answers of the owner of 2026-12-06 and 2026-12-07.

The slice in one sentence: with `ORGME_TOKEN_FILE` the token of that file logs in as the user `orgme`, with `ORGME_SUBSYSTEM_DIR` Odisee keeps its data in that folder and listens on `127.0.0.1:8080`, and Odisee answers `GET /health`, `GET /jobs/{id}`, and the JSON error body of rbe/orgme-contract, described in `shared/openapi.json`. Out of scope: a UI package, the XML of an invoice, OpenID Connect for OrgMe, and more than one user in subsystem mode.

Chosen by the agent, not asked:

- `ORGME_SUBSYSTEM_DIR` is the `var` folder, not `ODISEE_HOME` as [P-1](../proposals/P-1.md) says. The image keeps `application.jar`, `bin/`, and `etc/odiinst` in `ODISEE_HOME`, and an empty data folder has no `etc/odiinst`, so no office instance would start. Every data file still is in the data folder.
- The context path stays `/odisee` in subsystem mode. OrgMe calls `http://127.0.0.1:8080/odisee`, and one path shape holds in both modes.
- The token file is read at start, like the other subsystems. `OrgmeTokenFile` reads the variable from the environment, then from the system property of the same name, as `ODISEE_HOME` does.
- `GET /jobs/{id}` maps `succeeded` to `done`, gives `progress` as `null`, and names the file in `result` instead of its bytes.
- A 500 and a 503 answer have a fixed text. A 4xx answer keeps the message, because a client needs it to fix its request.
- `make contract-check` installs `@rbe/orgme-contract` v0.2.0 into `build/contract` and is no gate, because it needs `DEPS_TOKEN`.

Boundary and pattern: `OdiseeSecurityConfiguration` owns both logins. `OrgmeTokenFilter` runs before the bearer filter of Spring Security and only sets the user `orgme`. `OdiseePath` owns the folders, `SubsystemListener` owns the listener. `HttpStatuses` and the entry point of the security configuration are the only writers of an error body, both through `ErrorBody`.

- security: the token file is read at start; a file that another user can read or write stops the start; the token is compared in constant time and is in no log line; `/health` needs a login; the listener is loopback only in subsystem mode.
- privacy: the error body of a 5xx answer holds no internal message; the start log names the token file, not the token.
- ux-ui-design: no screen and no control.
- api-design: `GET /health` 200, `GET /jobs/{id}` 200 or 404, every 4xx and 5xx has `{"error"}`, 401 adds `WWW-Authenticate: Bearer`; `shared/openapi.json` and [ADR-0001](../adr/ADR-0001.md) change in this slice.
- observability: the start log names the data folder, the listener, and the token file; the rest is unchanged.
- performance: `/health` reads no file; the token file is read once at start.

## Develop

`OrgmeTokenFile` reads or creates the token file and refuses an open file. `OrgmeTokenFilter` logs in a request with that token as `orgme`, and the bearer token resolver then skips it, so the OpenID Connect check never sees it. A missing login answers 401 with `WWW-Authenticate: Bearer` and `{"error":"Authentication required"}`. `HttpStatuses` writes `ErrorBody` JSON. `HealthController` and `SubsystemHealth` answer `GET /health`. `DocumentController.showJobState` and `JobResponses.contractBody` answer `GET /jobs/{id}`. `OdiseePath.useSubsystemDir` moves `var`, `tmp`, and `deploy` into the data folder, and `SubsystemListener` sets `server.address`, `server.port`, and `server.ssl.enabled`. `shared/openapi.json` describes six operations, and `make contract-check` checks it. [ADR-0001](../adr/ADR-0001.md), [ADR-0003](../adr/ADR-0003.md), [ADR-0004](../adr/ADR-0004.md), [ADR-0006](../adr/ADR-0006.md), both guides, and the glossary state the rules. [W-37](../ROADMAP.md#w-37) records that an unknown path still answers the HTML page of the servlet container. The tests are `OrgmeTokenFileTest` (5), `SubsystemContractTest` (6), 5 new tests in `OdiseeSecurityConfigurationTest`, and `HttpStatusTest`, which now expects the JSON body. The language skills were r-jvm and r-shell for the Makefile.

## Review

No finding. Checked against [ADR-0001](../adr/ADR-0001.md), [ADR-0003](../adr/ADR-0003.md), [ADR-0004](../adr/ADR-0004.md), and [ADR-0006](../adr/ADR-0006.md) as changed in this slice.

- security: `OdiseeSecurityConfigurationTest` proves that the OrgMe token logs in as `orgme`, that a wrong token is 401 with the bearer challenge, that OpenID Connect still works beside it, and that an open token file stops the start. The filter is no Spring bean, so the servlet container does not run it outside the security chain.
- privacy: `HttpStatusTest` proves that a 500 and a 503 body do not contain the exception message.
- ux-ui-design: no screen and no control.
- api-design: `make contract-check` with `TOOLS=host` passed: `shared/openapi.json` follows the contract. The check prints "contract version 1", a known text defect of rbe/orgme-contract v0.2.0.
- observability: the start log names the data folder and the token file; no test reads the start log.
- performance: no new read per request beyond one comparison of the token.

`TOOLS=host make gates` ran with `MAVEN_MIRROR` set. `editorconfig`, `format`, `lint`, `test`, and `coverage` ran; `integration` did not run, because the cloud container has no Podman. No test starts the Grails application, so `GET /health` and `GET /jobs/{id}` through the URL mapping, the version from `grails.util.Metadata`, and the listener of subsystem mode were not run.

## Release

Not invoked yet.
