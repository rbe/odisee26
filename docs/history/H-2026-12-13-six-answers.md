---
id: H-2026-12-13-six-answers
title: Six answers of the owner on the simplification report
status: closed
adrs: [ADR-0002, ADR-0007]
skills: [r-develop, r-review, r-jvm, r-record, r-security]
roadmap: [W-41]
proposals: []
---

# Six answers of the owner on the simplification report

## Plan

`r-plan` was not invoked: the owner answered 6 numbered questions on 2026-12-13 (W-41). The hand-off per step stays. The state of a pool slot is roadmap row [W-39](../ROADMAP.md#w-39). The review of the Basic modules is roadmap row [W-40](../ROADMAP.md#w-40).

## Develop

19 `use` blocks that held one call of a category method are direct static calls now. `OOoFieldCategory.refreshTextFields` and `hasUserField` call `textFieldsSupplier` directly, because no caller sets the category for them any more.

The sample `test_7_ImageTest_pdf.xml` sends its 2 images as base64 text. Before, it named them with `file://`, and the service rejects that with status 422. `OdiseeClientLocalTest` posts the sample and counts 2 new images.

The functions `insertGraphicAtBookmark` and `insertGraphicAtEnd` of the Basic module `WriterGraphic` use a text cursor and the service `com.sun.star.text.TextGraphicObject`. Before, the first one needed the view cursor, and a hidden document has no view. `getLastInsertedGraphic` declares its variable. `InstructionPathsTest` calls both insert functions on a hidden document.

The 2 tests failed on `master`: both functions answered `False` and added no graphic. The cause was not in `WriterGraphic`. The modules `Document` and `WriterTemplate` did not compile, and then LibreOffice runs no function of the Basic library `Odisee`. Five functions declared a parameter again with `Dim`: `openWriter`, `openWriter_UTF8`, `openCalc`, `openImpress`, and `addVarAutoText`. The 4 open functions copy the media descriptor into a local array now, with the new function `extendPropertyValues`. `addVarAutoText` assigns its parameter. `InstructionPathsTest` calls `openWriter_New` and `openCalc`. A LibreOffice 24.2 in the cloud container reproduced the failure and ran the repaired functions.

The service image holds the 6 license texts under `licenses/`. The `Makefile` and the Gradle task `prepareOdiseeImage` copy them into the build context.

## Review

`make ids` and `make board-check` passed. CodeNarc ran in the cloud container on `webservice/src/main/groovy` and found no new violation. The six gates did not run: the cloud container has no Podman. CI runs them on the pull request. CI does not build the final stage of the service image on a pull request.

## Release

One pull request on `claude/project-thread-dwx5e2`.
