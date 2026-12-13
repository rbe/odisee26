# Roadmap

The things to do. A row is a feature, a defect, or a question, and is not done. `r-record` deletes the row when the slice closes. Its number is never issued again. The proposal cell is a link or empty.

| Id | Kind | Title | Proposal |
| --- | --- | --- | --- |
| <a id="w-1"></a>W-1 | defect | A request name, a macro name, a macro library, and a macro language pass a stricter allow-list than "no separator and no `..`" (old label B25, partial in wave 4) | |
| <a id="w-11"></a>W-11 | defect | A job that is `queued` or `running` when the service stops keeps that status in its job file until the retention time deletes the job, because no code resumes or fails it at startup | |
| <a id="w-12"></a>W-12 | defect | Two replicas that share one `ODISEE_HOME` can lose a job status update, because `JobStore` locks a job file only inside one JVM | |
| <a id="w-13"></a>W-13 | defect | `JobService` runs each job on a new thread of an unbounded cached pool, so the number of concurrent jobs has no upper limit | |
| <a id="w-15"></a>W-15 | question | Does CI run all six gates? CI runs `make test` and `make test-java`, which is the integration gate. Choices: add `make editorconfig`, `make format`, `make lint`, and `make coverage` to `.github/workflows/ci.yml`, or change the rule to say that CI runs only those two | |
| <a id="w-16"></a>W-16 | question | Which macro language and location may a request name? Choices: only `Basic` in `document`, `Basic` in `document` and `application`, or any value as now | |
| <a id="w-17"></a>W-17 | question | When does the first publish happen? Choices: create the tag `v2.6.0` and start `publish-container` by hand, or wait until a named feature is done | |
| <a id="w-27"></a>W-27 | feature | A JSON request is built into the DOM directly. Today `JsonRequest` writes XML text and the service parses it again (simplification report, service row 13; owner: later) | |
| <a id="w-28"></a>W-28 | feature | The service streams an output file to the response and does not read it fully into memory. The delete of the request folder moves after the response, for example to another thread (simplification report, service row 9; owner: later) | |
| <a id="w-29"></a>W-29 | feature | `S3ObjectStorage` keeps one S3 client per endpoint and key, and reads `etc/buckets` again only when its time stamp changed (simplification report, service row 11; owner: later) | |
| <a id="w-30"></a>W-30 | feature | `odilib` splits one config row with one read. Today it starts about 20 `awk` processes per instance and command (simplification report, service row 14; owner: later) | |
| <a id="w-31"></a>W-31 | feature | Only one `Profile.time` per instruction stays. Today 30 places build a label text, also when profiling is off (simplification report, service row 5; owner: skip for now, keep on the list) | |
| <a id="w-35"></a>W-35 | feature | A test listener starts a new JaCoCo session after each test class, so one Java process runs all unit tests and `make coverage` still gets its coverage map. Today `build.gradle.kts` starts one Java process per test class in every `make test`. Needs a change of `jacoco_cover_map.py` in RalfSkills. The saving is not measured (simplification report, build row 10; owner: change nothing now, keep on the list) | |
| <a id="w-38"></a>W-38 | defect | An unknown path and `/` answer HTTP 404 with the HTML page of the servlet container, not the JSON error body of rule 3 of rbe/orgme-contract. `OdiseeClientLocalTest` proves the HTML page today | |
| <a id="w-39"></a>W-39 | feature | One state field per pool slot in `OfficeConnectionFactory` replaces 4 maps or sets and 2 flags. First write tests that fix the order of drop, reload, and recover of today (simplification report, service row 11; owner: later) | |
| <a id="w-40"></a>W-40 | feature | Review the 19 Basic modules of `oxt/Odisee/ext/basic/Odisee/` and write a test for each function that template developers use. Today only `Basic.changeChar` and 2 functions of `WriterGraphic` have a test (owner: on the list) | |
