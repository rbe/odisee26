# Pipeline rules

The rules of the pipeline stand once, in the skills `r-project-setup` (the Make contract) and `r-github-pipeline` (the GitHub contract, the publish rules with `AUTO_PUBLISH`, versions, cleanup, and retention). This file does not repeat them. It holds only the facts of this repository and its divergences.

## This repository

| | |
| --- | --- |
| Image | `ghcr.io/rbe/odisee26` |
| Package | `rbe/odisee26` |
| Default branch | `master` |
| Toolchain | Gradle wrapper in Podman, `eclipse-temurin:21-jdk` (`gradle/Containerfile`). The container-starting targets add the Podman socket of the host |
| Release | `publish-github` attaches `odisee-<version>-linux-x86_64.zip` |
| Local project version | `2.6.0` in `build.gradle.kts`. Publish does not read it |

`make setup`, `make build`, and `make test` are the Gradle calls. The workflow checks out, uploads and downloads artifacts, and calls `make`. `make login` reads `REGISTRY_USER` and `REGISTRY_TOKEN` and runs `podman login ghcr.io`. `build` stages `build/dist/application.jar` and `build/dist/odisee-linux-x86_64.zip`. `test` needs `setup`, so it runs beside `build`. The `test` job runs the six gates. `make integration` runs `make test-java`, the LibreOffice proof, so a failure gates both publish jobs.

`make publish-container` (`container.mk`) pushes one manifest for `linux/amd64` and `linux/arm64`.

The published version is `make version`. A repository tag `v2.6.0` plus run `42` is `2.6.0-42`. This pipeline does not create that git tag. Pushing the tag does not publish. After the tag exists, start `publish-container` or `publish-github` from the Actions tab, or push the default branch when `AUTO_PUBLISH` is `true`.

## Divergences

Each entry names the shared rule, what differs, and why.

- Rule: the toolchain runs in a pinned image. Here: every target runs the Gradle wrapper in Podman, in the image of `gradle/Containerfile` (`eclipse-temurin:21-jdk` plus make, git, and the podman client). The host needs no JDK. `test-java`, `test-office`, `test-minio`, `stack`, `stop`, `rm`, and `clean-images` run `GRADLE_PODMAN`. That is the same image with the Podman socket of the host and the host network. `make podman-socket` starts the socket when it is off. Why: those Gradle tasks start LibreOffice, MinIO, and Keycloak through that socket and connect to their published ports on 127.0.0.1. The container that runs Gradle can start other containers on the host, so these targets stay out of `make test`.
- Rule: there is a `docs` job when the repo renders documentation. Here: there is no `docs` job. `packageDistribution` runs `:documentation:asciidoctor` and stores the HTML in the zip under `docs/`. Why: the book is contents of the release, and a `docs` job would render it a second time.
- Rule: `publish-github` releases the tested JAR. Here: `publish-github` releases the Linux zip. The zip holds the service, `odictl`, the Java client, the source of the Oracle, PHP, and VB.NET clients, the LibreOffice extension, and the HTML book. Why: that zip is the installable product. The image is the other delivery.
- Rule: the image is built from the repository root `Containerfile`. Here: the `Containerfile` is `webservice/src/main/container/Containerfile`, and there is no root `Containerfile`. `IMAGE_PREPARE` copies that tree, without `var/`, the tested boot JAR as `webservice.jar`, and `.containerignore` into `build/image-context`. `IMAGE_CONTEXT` and `CONTAINERFILE` name that copy. Why: the image is Ubuntu with headless Writer, Calc, and Impress. The copies are named files, so `.claude/`, `CLAUDE.md`, and `docs/` are not layers. The HTML book stays in the zip.
- Rule: laptop-only targets are outside the job graph. Here: `stack`, `user`, `token`, `pull`, `run`, `stop`, `rm`, `clean-images`, `test-office` and `test-minio` stay in the Makefile. No job calls them. Why: they are the local operator commands. Podman remains the only engine.
- Rule: `make ci` runs `setup build test docs report`. Here: `SDLC_CI` is `setup build test report`. The `ci` comment inside `sdlc.mk` still names `docs`. `make help` prints the targets that actually run. Why: there is no `docs` target to call.
- Rule: `.editorconfig` is the template of `r-project-setup`. Here: the Gradle files use 4 spaces. Java, Groovy, XML, AsciiDoc, and the help text of `odictl` set no indent size. The files in `oxt/Odisee/`, `clients/client-vbnet/`, the licence texts, and the XHTML DTDs set no property. Why: google-java-format owns the Java layout, and the other files align columns. LibreOffice, Visual Studio, and third parties write the unchecked files.
- Rule: the artifact `report-test` holds `build/logs`, `build/summaries`, `build/test-results`, `build/coverage`, and `build/reports`. Here: it also holds `webservice/build/test-results`, `webservice/build/reports`, `clients/client-java/build/test-results`, `oxt/build/test-results`, and `clients/client-java/build/java-client-server.log`. Why: the Gradle subprojects write their reports under their own `build/` directories, not under the root `build/`.
