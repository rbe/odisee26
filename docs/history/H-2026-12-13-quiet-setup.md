---
id: H-2026-12-13-quiet-setup
title: make setup resolves the dependencies without printing their trees
status: started
adrs: []
skills: [r-jvm, r-record]
roadmap: []
proposals: []
---

# make setup resolves the dependencies without printing their trees

## Plan

`r-plan` was not invoked. On 13 December 2026 the owner accepted proposal P3 of the RalfSkills token cost report of 12 December 2026. In CI, `make setup` printed the Gradle dependency trees of four projects, which the report measured as 153,150 tokens.

## Develop

`_setup` in the `Makefile` runs the four `dependencies` tasks with `-q` and sends their output to `/dev/null`, as the Gradle template of `r-jvm` does. Gradle still resolves the dependencies into the cache, and an error still goes to stderr.

## Review

`make setup` passed in a cloud session on 13 December 2026 with `TOOLS=host` and a Maven mirror, because Maven Central answered 429. Its log has 19 lines. `TOOLS=host make gates` passed, and it skipped `make integration`, which CI runs.
