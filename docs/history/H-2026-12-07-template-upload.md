---
id: H-2026-12-07-template-upload
title: A user uploads a template, and odictl imports a directory of templates
status: started
adrs: [ADR-0004]
skills: [r-plan, r-develop, r-jvm, r-shell, r-security, r-privacy, r-ux-ui-design, r-api-design, r-observability, r-performance]
roadmap: [W-24]
proposals: [P-1]
---

# A user uploads a template, and odictl imports a directory of templates

## Plan

This slice is the template upload part of [P-1](../proposals/P-1.md). The token-file login, the subsystem mode, `GET /health`, `GET /jobs/{id}`, the error body, and `shared/openapi.json` are the next slice of [P-1](../proposals/P-1.md), and W-24 stays open for them.

The slice in one sentence: a logged-in user sends a template file to `POST /template/{name}`, Odisee stores it as the next revision under `var/user/{user}/template/{name}/rev/`, and `odictl templates USER DIRECTORY` copies the template files of a directory that the user does not have yet. Out of scope: deleting a template, a UI, and a second login.

The owner answered on 2026-12-07: a template reaches the user directory by upload, and `odictl` may import many existing templates at once, as in "index this directory".

The owner answered on 2026-12-07: an upload of a name that exists adds the next revision. The other choices were to replace the file and to refuse with HTTP 409. Odisee already reads `Name/rev/N.ott` and uses the highest revision by default, so older invoices can be made again with their layout.

Chosen by the agent, not asked:

- The route is `POST /template/{name}`, beside `GET /template/{name}`. The body is the file itself, not a form. The answer is 201 with the same JSON as `GET /template/{name}`.
- Odisee accepts a Writer, Calc, or Impress template (`.ott`, `.ots`, `.otp`). It reads the `mimetype` entry of the file and takes the extension from it. Another file is HTTP 422. A body over 10 MiB is HTTP 413. An empty body is HTTP 400.
- `odictl templates` copies only a file name that the template directory does not have, and prints one line for each copied and each skipped file. It writes no revision number itself, so the server stays the only writer of revisions.

Boundary and pattern: `TemplateUpload` in `org.odisee.document` owns the write into the template directory of one user. `TemplateController` calls it and `TemplateCatalog`. `TemplateLocator.revisions` gives the highest revision. No other code writes into a template directory.

- security: one new authenticated route takes a file body; the caller writes only under its own `var/user/{name}/template`; the name passes `SafePaths.requireSimpleName`; the body has a 10 MiB bound and must be an ODF template zip.
- privacy: a template can hold personal text; Odisee logs the user, the template name, the revision, and the size, and never the content.
- ux-ui-design: no screen and no control.
- api-design: `POST /template/{name}` answers 201 with the catalog JSON; failures use `HttpStatuses`, the one error handler; the route does not change the request contract of [ADR-0001](../adr/ADR-0001.md).
- observability: one log line for each stored upload; a failed upload logs its message through the existing controller pattern.
- performance: the largest input is 10 MiB; Odisee reads the body once into memory and opens the zip once to read `mimetype`.

[ADR-0004](../adr/ADR-0004.md) changes: a user may also add a template by upload, and `odictl templates` imports a directory.

## Develop

`TemplateUpload` reads at most 10 MiB of the body, reads the `mimetype` entry of the zip, and writes the file as the next revision under `template/{name}/rev/`. It stages the file in that directory and links it to its final name, so an upload never replaces a revision; a lost race takes the next number. `TemplateController.upload` answers `POST /template/{name}` with HTTP 201 and the catalog JSON, and logs the user, the template name, the revision, and the size. `odictl templates USER DIRECTORY` copies the template files of a directory that the template directory of that user does not have. [ADR-0004](../adr/ADR-0004.md), the Administrators Guide, the Users Guide, and the glossary state the new rules. `TemplateUploadTest` proves [ADR-0004](../adr/ADR-0004.md) with 7 tests, among them one that runs `odictl templates` with bash. The language skills were r-jvm for the Groovy files and r-shell for `odictl`. `TOOLS=host make test` passed with 241 tests; it needed `MAVEN_MIRROR` because Maven Central answered HTTP 429.

## Review

Finding, fixed in this slice: a zip with a correct `mimetype` entry and no `content.xml` became the newest revision, and every later `GET /template/{name}` answered HTTP 422. `TemplateUpload` now reads the staged file with `TemplateCatalog.readInventory` before it links it, and `TemplateUploadTest` covers that file.

- security: the route needs a login like every route except `/ready`; the template name passes `SafePaths.requireSimpleName`; the body is bounded to 10 MiB and must be a readable ODF template; the write stays under the template directory of the caller.
- privacy: the log line holds the user, the template name, the revision, and the size, and no content; the test fixtures hold no personal data.
- ux-ui-design: no screen and no control.
- api-design: `POST /template/{name}` answers 201 with the catalog JSON; `HttpStatuses` turns each failure into its status; `shared/openapi.json` does not exist yet and is the next slice of [P-1](../proposals/P-1.md).
- observability: one info line for each stored upload; a failed upload logs its message and its stack trace through the controller.
- performance: Odisee holds at most 10 MiB of one upload in memory, reads the `mimetype` entry once, and reads `content.xml` once.

`TOOLS=host make gates` ran with `MAVEN_MIRROR` set, because Maven Central answered HTTP 429. `editorconfig`, `format`, `lint`, `test`, and `coverage` ran; `integration` did not run, because the cloud container has no Podman. CI runs it on the pull request. Diff coverage is 72%: no unit test calls `TemplateController.upload` or the URL mapping, and those 9 lines are covered only when a person or a client calls the route.

## Release

Not invoked yet.
