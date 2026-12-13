# Pipeline rules

The rules of the pipeline stand once, in the skills `r-project-setup` (the Make contract) and `r-github-pipeline` (the GitHub contract, the publish rules with `AUTO_PUBLISH`, versions, cleanup, and retention). This file does not repeat them. It holds only the facts of this repository and its divergences.

## This repository

| | |
| --- | --- |
| Image | `ghcr.io/rbe/odisee26` |
| Package | `rbe/odisee26` |
| Default branch | `master` |
| Local project version | `2.6.0` in `build.gradle.kts`. Publish does not read it |

`test-java`, `test-office`, `test-minio`, `stack`, `stop-stack`, `rm`, and `clean-images` run `GRADLE_PODMAN` of `jvm.mk`, because their Gradle tasks start containers through the Podman socket of the host.

`make setup`, `make build`, and `make test` are the Gradle calls. The workflow checks out, uploads and downloads artifacts, and calls `make`. `make login` reads `REGISTRY_USER` and `REGISTRY_TOKEN` and runs `podman login ghcr.io`. `build` stages `build/dist/application.jar` and `build/dist/Odisee.oxt`. `docs` renders the HTML book into `build/docs`. `test` needs `setup`, so it runs beside `build`. The `test` job runs the six gates. `make integration` runs `make test-java`, the LibreOffice proof, so a failure gates the publish job.

`make publish-container` (`container.mk`) pushes one manifest for `linux/amd64` and `linux/arm64`.

The published version is `make version`. A repository tag `v2.6.0` plus run `42` is `2.6.0-42`. This pipeline does not create that git tag. Pushing the tag does not publish. After the tag exists, start `publish-container` from the Actions tab, or push the default branch when `AUTO_PUBLISH` is `true`.

## Divergences

Each entry names the shared rule, what differs, and why.

- Rule: `make test-changed` passes the selected tests to `TEST_CHANGED_RUNNER`. Here: `TEST_CHANGED_RUNNER` names the three Gradle modules with unit tests, `:webservice:test :clients:client-java:test :oxt:test`. Why: `gradle test --tests X` fails on a module that has no class `X`, and odisee26 is the only project with more than one Gradle module.
- Rule: the image is built from the repository root `Containerfile`. Here: the `Containerfile` is `webservice/src/main/container/Containerfile`, and there is no root `Containerfile`. `IMAGE_PREPARE` copies that tree, without `var/`, the tested boot JAR as `webservice.jar`, and `.containerignore` into `build/image-context`. `IMAGE_CONTEXT` and `CONTAINERFILE` name that copy. Why: the image is Ubuntu with headless Writer, Calc, and Impress. The copies are named files, so `.claude/`, `CLAUDE.md`, and `docs/` are not layers. The HTML book is not in the image.
- Rule: laptop-only targets are outside the job graph. Here: `stack`, `user`, `token`, `pull`, `stop-stack`, `rm`, `clean-images`, `test-office` and `test-minio` stay in the Makefile. No job calls them. `run` and `stop` come from `container.mk` with `RUN_IMAGE = 1`, so `make run` starts the local image in the pod `odisee26-pod`. Why: they are the local operator commands. Podman remains the only engine.
- Rule: `.editorconfig` is the template of `r-project-setup`. Here: the Gradle files use 4 spaces. Java, Groovy, XML, AsciiDoc, and the help text of `odictl` set no indent size. The files in `oxt/Odisee/`, `clients/client-vbnet/`, the licence texts, and the XHTML DTDs set no property. Why: google-java-format owns the Java layout, and the other files align columns. LibreOffice, Visual Studio, and third parties write the unchecked files.
