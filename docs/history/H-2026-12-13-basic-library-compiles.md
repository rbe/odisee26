---
id: H-2026-12-13-basic-library-compiles
title: The Odisee Basic library compiles again
status: closed
adrs: []
skills: [r-develop, r-record]
roadmap: [W-40]
proposals: []
---

# The Odisee Basic library compiles again

## Plan

`r-plan` was not invoked. Since `c241c17`, 2 tests of `InstructionPathsTest` failed on `master`: the `WriterGraphic` functions inserted no graphic.

## Develop

LibreOffice ran no function of the library `Odisee`. `Document` and `WriterTemplate` declared a parameter again with `Dim`. LibreOffice then does not compile the library. `Document` now uses `mediaDescriptor` and `appendPropertyValue`. `addVarAutoText` assigns its parameter.

## Review

On the host, LibreOffice 24.2 with the changed extension inserted the graphic with both functions. `openWriter` and `openWriter_UTF8` gave the expected media descriptor.

## Release

The merge of the branch `claude/fix-graphic-tests` into `master` ships this slice.
