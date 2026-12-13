---
id: H-2026-12-13-pod-https
title: HTTPS under OrgMe, contract version 3
status: closed
adrs: [ADR-0004]
skills: [r-develop, r-jvm, r-shell, r-record]
roadmap: []
proposals: []
---

# HTTPS under OrgMe, contract version 3

## Plan

`r-plan` was not invoked. On 2026-12-13 the owner chose HTTPS inside the OrgMe pod too, with the certificate file in the data folder (rule 12 of rbe/orgme-contract, version 3).

## Develop

`entrypoint.sh` writes a self-signed `tls/cert.pem` and `tls/key.pem` when one is missing or expired: in `var`, or in `ORGME_SUBSYSTEM_DIR` under OrgMe. `SubsystemListener` sets HTTPS on `127.0.0.1:8080` with those files. `GET /health` names contract 3. [ADR-0004](../adr/ADR-0004.md) says HTTPS.

## Review

The JAR, run on the host with the functions of `entrypoint.sh`, served HTTPS alone and under OrgMe. Under OrgMe, curl trusted only `tls/cert.pem`. Plain HTTP got 400.

## Release

The merge of the branch `claude/project-thread-liuxgr` into `master` ships this slice.
