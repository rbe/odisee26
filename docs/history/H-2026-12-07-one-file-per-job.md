---
id: H-2026-12-07-one-file-per-job
title: One file per job, and jobs older than 7 days are deleted
status: closed
adrs: [ADR-0006]
skills: [r-develop, r-review, r-jvm, r-record, r-security, r-privacy]
roadmap: [W-33]
proposals: []
---

# One file per job, and jobs older than 7 days are deleted

## Plan

`r-plan` was not invoked: the owner answered row 13 of the service rows of the simplification report with "do" and chose a retention of 7 days with a setting on 2026-12-07 (W-33). The answer closes the roadmap question on the retention of job files.

## Develop

`JobStore` writes `var/user/{name}/jobs/{id}.json`. Before, each update read and wrote the whole `jobs.json` of the user. `JobService.submit` deletes each job of the user that is older than `odisee.jobs.retention.days`, with its directory `output/{id}`. `JobApiTest` proves the file per job, the retention, the setting, and the delete on a new job.

## Review

`make ids` and `make board-check` passed. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
