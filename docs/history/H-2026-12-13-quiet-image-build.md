---
id: H-2026-12-13-quiet-image-build
title: Package installs in the image build print no package lines
status: started
adrs: []
skills: [r-github-pipeline, r-record]
roadmap: []
proposals: []
---

# Package installs in the image build print no package lines

## Plan

`r-plan` was not invoked. On 13 December 2026 the owner accepted proposal P8 of the RalfSkills token cost report. RalfSkills states it as rule R-209 (rbe/ralfskills#122): a package install in a Containerfile sends its standard output to `/dev/null`, and errors stay on standard error.

## Develop

`tools/Containerfile` and `webservice/src/main/container/Containerfile`: `apt-get update` and `apt-get install` run with `-qq` and send their output to `/dev/null`. The LibreOffice image of the second file printed 33,778 tokens in the CI `test` job before.

## Review

`TOOLS=host make gates` passed in a cloud session on 13 December 2026 and skipped `make integration`, which builds the LibreOffice image. CI runs it.
