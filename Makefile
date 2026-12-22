# Odisee frontend. This file is the how-to. `make` and `make help` list every target.
# Run make from the repository root. .claude/skills/r-github-pipeline/sdlc.mk is the shared pipeline makefile.
# APM installs it from rbe/ralfskills (apm.yml, apm.lock.yaml).
# The Makefile is the interface. A laptop and CI run the same targets.
# Podman is the only container engine.
#
# Local stack:
#   make run
#   make user
#   make token
#   POST Authorization: Bearer to https://127.0.0.1:8448/odisee/document/generate (self-signed certificate)
#
# `make run` builds the local image and starts odisee, MinIO, and Keycloak in the pod odisee26-pod.
# Only https://127.0.0.1:8448 is open on the host. MinIO (9000) and Keycloak (8080) listen on
# 127.0.0.1 inside the pod. The data stays in the volumes odisee26-var, odisee26-etc,
# odisee26-minio, and odisee26-keycloak. make stop removes the pod and keeps the volumes.
#
# `make user` runs `odictl user` inside the odisee container of `make run`.
# USER_NAME defaults to press.
# It prints the client id and secret (client_id and client_secret).
# Pass those to make token as CLIENT_ID and CLIENT_SECRET.
# odictl writes var/user/USER_NAME and etc/oidc under /home/odisee in that container.
# The host needs no bash 4 and no flock.
# This file does not contain a secret of a deployment. The passwords below open only this local pod.
#
# `make bucket` creates the MinIO bucket odisee and names it in etc/buckets for USER_NAME.
#
# `make token` reads CLIENT_ID and CLIENT_SECRET from the environment.
# A missing value fails with one line.
#
# GitHub image:
# The workflow is CI, `.github/workflows/ci.yml`. Each job runs the make target with its name.
# The publish and version rules are in docs/pipeline-rules.md.
# make pull VERSION=2.6.0-42 pulls a published image. VERSION is required. IMAGE is ghcr.io/rbe/odisee26.
# The image copies named files. It excludes .claude/, CLAUDE.md, and docs/.
#
# JUnit:
# make test runs the unit tests. It does not start a container.
# make test-office runs GenerationBasisTest and InstructionPathsTest against LibreOffice.
# make test-minio stores one object in MinIO and reads it back.
# make test-java runs the Java client against a local server and LibreOffice.
# make ci runs setup, build, test, and report. It does not publish and it does not run test-java.
# The CI job test runs make test, then make integration (test-java and test-office), so both gate a publish.
# The JUnit targets test-office, test-minio, and test-java start their own containers.
# They do not use the pod of make run.
#
# Remove:
# make rm removes the test containers.
# make clean-images removes them and the images that the test targets and make run pulled or built
# for them. Run make stop first.
# A missing container or image is success. Other images on the machine stay.
#
# setup:
# make setup resolves Gradle dependencies. Gradle runs in Podman with JDK 21 (tools/Containerfile).
# The host needs no JDK.
# On a Mac the Podman binary is /opt/homebrew/bin/podman or /usr/local/bin/podman.
# Gradle checks PATH and then those two paths (gradle/podman-executable.gradle.kts).

.DEFAULT_GOAL := help

IMAGE ?= ghcr.io/rbe/odisee26
PACKAGE ?= rbe/odisee26
KEEP_VERSIONS ?= 2
HELP_LEAD ?= Odisee. The Makefile is the interface. A laptop and CI run the same targets.
OWNER ?= rbe
# setup, build, and test run the Gradle wrapper in Podman, in the tool image
# that tool-image.mk of r-project-setup builds from tools/Containerfile (JDK 21,
# make, git, and the podman client). GRADLE_TOOL_IMAGE names it. The work tree is mounted at its
# own path, so a path in a test is the same path on the host.
JDK_IMAGE ?= docker.io/library/eclipse-temurin:21-jdk
# jvm.mk would default GRADLE_VERSION to another version. This project uses the wrapper version below.
GRADLE_VERSION ?= 8.14.5
# GRADLE_IMAGE is the stock Gradle image of make wrapper. Its JDK is 21, as JDK_IMAGE is.
GRADLE_IMAGE ?= docker.io/library/gradle:$(GRADLE_VERSION)-jdk21
# GRADLE_RUN of jvm.mk builds the podman run line: the network, the Maven mirror,
# CI, the Gradle cache, and the work tree. GRADLE_RUN_ARGS adds what is local here:
# --init, GITHUB_RUN_NUMBER, and the work tree mounted at its own path, so a path in a
# test is the same path on the host. Its -w replaces the /work of jvm.mk. A caller
# adds more arguments, such as -e for a proxy, in the environment or with
# `make GRADLE_RUN_ARGS=...`. `override` keeps the mount when a caller sets the variable.
override GRADLE_RUN_ARGS += --init -e GITHUB_RUN_NUMBER -v "$(CURDIR)":"$(CURDIR)":Z -w "$(CURDIR)"

# The targets that run Gradle with Podman write their output to
# build/logs/<target>.log through LOG_RUN of contract.mk. They print one
# line, or the end of the log on failure. In CI they print all output.

# The command variables of the Make contract. Each runs the real recipe
# below through SDLC_LOG, which writes build/logs and build/summaries.
SETUP_CMD = @$(call SDLC_LOG,setup,_setup)
BUILD_CMD = @$(call SDLC_LOG,build,_build)
TEST_CMD = @$(call SDLC_LOG,test,_test)
# The gates. Gradle runs in Podman. Spotless runs google-java-format on the Java files and
# leaves Groovy and Kotlin files alone. Checkstyle is the linter of Java and CodeNarc is the linter of Groovy.
FORMAT_CMD = $(GRADLE) spotlessCheck
FORMAT_FIX_CMD = $(GRADLE) spotlessApply
LINT_CMD = $(GRADLE) checkstyleMain checkstyleTest codenarcMain codenarcTest
# The one integration entry: test-java, then test-office. It starts its own containers through the Podman socket.
INTEGRATION_CMD = @$(THIS_MAKE) --no-print-directory test-java test-office
# jacocoRepoReport and testRepoReport come from reports.gradle of the r-jvm skill. They cover
# every module that applies jacoco. jacoco_cover_map.py names the tests that cover each source
# file, and diff-cover reads the repo report and writes build/coverage/diff.md.
COVERAGE_CMD = set -eu; \
	$(GRADLE) test jacocoRepoReport testRepoReport; \
	files=$$(find . \( -path ./apm_modules -o -path ./node_modules -o -path ./.claude \) -prune -o -path '*/build/jacoco/test.exec' -print | sed 's|^\./||' | sort | tr '\n' ' '); \
	$(PYTHON) .claude/skills/r-project-report/scripts/jacoco_cover_map.py $$files; \
	report=build/reports/jacoco/repo/jacocoRepoReport.xml; \
	repo=build/reports/jacoco/repo/jacocoRepo.xml; \
	$(PYTHON) .claude/skills/r-project-report/scripts/jacoco_repo_paths.py "$$report" "$$repo"; \
	$(PYTHON) .claude/skills/r-project-report/scripts/jacoco_summary.py "$$repo"; \
	REPORT="$$repo" $(DIFF_COVER)
# The modules that have unit tests. --tests filters the classes that the coverage map names.
TEST_CHANGED_RUNNER = $(GRADLE) :webservice:test :clients:client-java:test :oxt:test
TEST_CHANGED_ARG = --tests
# login comes from the contract: podman login ghcr.io with REGISTRY_USER and REGISTRY_TOKEN.
PUBLISH_IMAGE = 1
# make install writes a launcher that runs the image. The service listens on
# 8443 inside the image (EXPOSE 8443 in webservice/src/main/container/Containerfile), HTTPS only,
# with a self-signed certificate that entrypoint.sh writes to var/tls.
# make run and the launcher bind host port 8448 on 127.0.0.1. references/ports.md
# of r-github-pipeline holds the port rules.
INSTALL_LAUNCHER = 1
# make run and make stop come from container.mk. run builds the image and
# starts it in the pod POD (odisee26-pod) with the members MinIO and Keycloak.
# gradle/pod-images.properties names their images. The containers of a pod share
# one network, so each reaches the others on 127.0.0.1. MinIO and Keycloak listen
# only there. The MinIO image cannot write a new volume as its own user, so it runs as root.
RUN_IMAGE = 1
PORT = 8443
HOST_PORT = 8448
include gradle/pod-images.properties
KEYCLOAK_URL = http://127.0.0.1:8080
MINIO_URL = http://127.0.0.1:9000
RUN_PREPARE = for image in "$(MINIO_IMAGE)" "$(KEYCLOAK_IMAGE)"; do \
	podman image exists "$$image" || podman pull --quiet "$$image"; done
RUN_ARGS = -v odisee26-var:/home/odisee/var -v odisee26-etc:/home/odisee/etc \
	-e ODISEE_KEYCLOAK_ISSUER=$(KEYCLOAK_URL)/realms/odisee \
	-e ODISEE_KEYCLOAK_ADMIN=admin -e ODISEE_KEYCLOAK_ADMIN_PASSWORD=admin
POD_MEMBERS_CMD = printf '%s\n' "minio $(MINIO_IMAGE)" "keycloak $(KEYCLOAK_IMAGE)"
# POD_MEMBER_PREPARE runs in the shell that starts the member, so it hands the
# arguments of each member to POD_MEMBER_ARGS as "$$@".
POD_MEMBER_PREPARE = case "$$name" in \
	minio) set -- --user 0:0 -v odisee26-minio:/data \
		-e MINIO_ROOT_USER=odisee -e MINIO_ROOT_PASSWORD=odisee-secret \
		--entrypoint '["minio","server","/data","--address","127.0.0.1:9000","--console-address","127.0.0.1:9001"]' ;; \
	keycloak) set -- -v odisee26-keycloak:/opt/keycloak/data \
		-v "$(CURDIR)/webservice/src/main/container/keycloak/odisee-realm.json:/opt/keycloak/data/import/odisee-realm.json:ro,Z" \
		-e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e KC_BOOTSTRAP_ADMIN_PASSWORD=admin \
		--entrypoint '["/opt/keycloak/bin/kc.sh","start-dev","--import-realm","--http-host=127.0.0.1","--hostname=$(KEYCLOAK_URL)"]' ;; \
	esac
POD_MEMBER_ARGS = "$$@"
# The image is built from a context that holds the tested JAR, Odisee.oxt, and the license texts. container.mk
# builds it for one platform in the build job and for PLATFORMS when it publishes.
# The Containerfile is copied into the context, so CONTAINERFILE names that copy.
IMAGE_CONTEXT = build/image-context
CONTAINERFILE = build/image-context/Containerfile
IMAGE_PREPARE = rm -rf build/image-context; \
	mkdir -p build/image-context; \
	cp -a webservice/src/main/container/. build/image-context/; \
	rm -rf build/image-context/var; \
	cp .containerignore build/image-context/.containerignore; \
	test -f build/dist/application.jar; \
	cp build/dist/application.jar build/image-context/webservice.jar; \
	test -f build/dist/Odisee.oxt; \
	cp build/dist/Odisee.oxt build/image-context/Odisee.oxt; \
	mkdir -p build/image-context/licenses; \
	cp documentation/src/docs/asciidoc/LICENSE/* build/image-context/licenses/
IMAGE_BUILD_ARGS = --layers --build-arg projectVersion=$${version:-LocalBuild}
# USER_NAME is the Keycloak user of `make user`. NAME stays the repository
# name of sdlc.mk, so the local image is localhost/odisee26:local.
USER_NAME ?= press
GH_REPO ?= $(PACKAGE)
# The integration tests start their own containers with Testcontainers.
# With TOOLS=host, make gates skips integration and records the skip.
# CI runs it.
CONTAINER_GATES = integration

# make docs renders the HTML book with Asciidoctor into build/docs. CI uploads it.
RENDER_DOCS = 1
DOCS_CMD = set -eu; \
	$(GRADLE) :documentation:asciidoctor; \
	rm -rf build/docs; \
	mkdir -p build/docs build/summaries; \
	cp -a documentation/build/docs/. build/docs/; \
	printf '\# docs\n\n%s HTML files.\n' "$$(find build/docs -type f -name '*.html' | wc -l | tr -d ' ')" > build/summaries/docs.md

include .claude/skills/r-github-pipeline/sdlc.mk
# wrapper, jvm-tooling, and the GRADLE_RUN line. podman-socket comes from tools.mk. GRADLE_IMAGE, JDK_IMAGE, and GRADLE_VERSION above win over its defaults.
include .claude/skills/r-jvm/jvm.mk

export CLIENT_ID
export CLIENT_SECRET

# make test-php checks the syntax of each PHP file of clients/client-php and runs
# clients/client-php/src/test/JsonRequestTest.php. PHP runs in Podman without a network.
# With TOOLS=host, php of the host runs. make test runs this target.
PHP_IMAGE ?= docker.io/library/php:8.3-cli-alpine
ifeq ($(value TOOLS),host)
PHP_RUN =
else
TOOL_RUN_ARGS = --network none
PHP_RUN = $(TOOL_RUN) $(PHP_IMAGE)
endif

.PHONY: ensure-podman user bucket token test-office test-minio test-java test-php pull rm clean-images

# Podman must be on PATH. In CI, a runner without containers.conf gets one that works without systemd.
# On a laptop this target writes no file, so it keeps the Podman settings of the user.
ensure-podman:
	@set -eu; \
	pkgs="$${PODMAN_PACKAGES:-podman}"; \
	if ! command -v podman >/dev/null 2>&1; then \
		if command -v sudo >/dev/null 2>&1 && command -v apt-get >/dev/null 2>&1; then \
			sudo apt-get update; \
			sudo DEBIAN_FRONTEND=noninteractive apt-get install -y $$pkgs; \
		else \
			echo "podman is required on PATH." >&2; \
			exit 1; \
		fi; \
	fi; \
	conf="$$HOME/.config/containers/containers.conf"; \
	if [ -n "$${CI:-}" ] && [ ! -e "$$conf" ]; then \
		mkdir -p "$$HOME/.config/containers"; \
		printf '%s\n' '[engine]' 'cgroup_manager = "cgroupfs"' 'events_logger = "file"' > "$$conf"; \
	fi

# The recipes of setup, build, and test come from the Make contract and
# run SETUP_CMD, BUILD_CMD, and TEST_CMD.

test-java: ## Match CI: Java client office proof. Starts its own containers, not the pod of make run
	@$(call SDLC_LOG,test-java,_test-java)

test-php: ## PHP client. Check the syntax of each PHP file and run JsonRequestTest.php
	@set -eu; \
	$(PHP_RUN) sh -c 'set -eu; for f in $$(find clients/client-php -name "*.php"); do php -l "$$f" >/dev/null; done; php clients/client-php/src/test/JsonRequestTest.php'

test-office: ## Match CI: LibreOffice tests 1-3 and one request per instruction. Starts its own container, not the pod of make run
	+@$(call LOG_RUN,test-office,_test-office)

_test-office:
	$(GRADLE_PODMAN) :webservice:libreOfficeTest

test-minio: ## MinIO store test. Starts its own container, not the pod of make run
	+@$(call LOG_RUN,test-minio,_test-minio)

_test-minio:
	$(GRADLE_PODMAN) :webservice:minioTest

# $(call WAIT_IN_POD,NAME,URL) waits in the odisee container until the server NAME answers URL.
WAIT_IN_POD = podman exec "$(NAME)" curl -fs --retry 60 --retry-delay 2 --retry-connrefused -o /dev/null $(2) \
	|| { printf '%s\n' "$(1) does not answer in the pod. Run make run first." >&2; exit 1; }

user: ## After run. Run odictl user in the odisee container. USER_NAME defaults to press. Prints the client id and secret
	@set -eu; \
	$(call WAIT_IN_POD,Keycloak,$(KEYCLOAK_URL)/realms/odisee); \
	podman exec "$(NAME)" odictl user "$(USER_NAME)"

bucket: ## After user. Create the MinIO bucket odisee and name it in etc/buckets for USER_NAME
	@set -eu; \
	$(call WAIT_IN_POD,MinIO,$(MINIO_URL)/minio/health/live); \
	s3="podman exec $(NAME) curl -sS -o /dev/null --aws-sigv4 aws:amz:us-east-1:s3 --user odisee:odisee-secret"; \
	$$s3 -f -I $(MINIO_URL)/odisee 2>/dev/null || $$s3 -f -X PUT $(MINIO_URL)/odisee; \
	podman exec "$(NAME)" odictl bucket "$(USER_NAME)" $(MINIO_URL) us-east-1 odisee odisee odisee-secret

token: ## After user. Request a client-credentials token. Set CLIENT_ID and CLIENT_SECRET
	$(if $(and $(CLIENT_ID),$(CLIENT_SECRET)),,$(error CLIENT_ID and CLIENT_SECRET are required))
	@podman exec "$(NAME)" curl -s -X POST $(KEYCLOAK_URL)/realms/odisee/protocol/openid-connect/token \
		-d grant_type=client_credentials \
		-d "client_id=$${CLIENT_ID}" \
		-d "client_secret=$${CLIENT_SECRET}"

pull: ## Published GitHub image. VERSION is required, for example 2.6.0-42
	$(if $(VERSION),,$(error VERSION is required, for example 2.6.0-42))
	podman pull -q "$(IMAGE):$(VERSION)"

rm: ## Remove the test containers. A missing container is success
	+@$(call LOG_RUN,rm,_rm)

_rm:
	$(GRADLE_PODMAN) :webservice:removeOdiseeContainers

clean-images: ## After stop. Remove the test containers, the test images, and the MinIO and Keycloak images
	+@$(call LOG_RUN,clean-images,_clean-images)

_clean-images:
	$(GRADLE_PODMAN) :webservice:cleanOdiseeImages

# make contract-check checks shared/openapi.json against the OrgMe subsystem contract
# (rule 10 of rbe/orgme-contract). npm installs the private package @rbe/orgme-contract
# at CONTRACT_REF into build/contract, so git needs DEPS_TOKEN. Node runs in Podman.
# With TOOLS=host, node, npm, and git of the host run, and git may use its own login.
NODE_IMAGE ?= docker.io/library/node:24
CONTRACT_REF ?= v0.7.0
CONTRACT_CHECK = set -eu; rm -rf build/contract; mkdir -p build/contract; cd build/contract; \
	echo "{}" > package.json; \
	npm install --no-audit --no-fund --silent "github:rbe/orgme-contract\#$(CONTRACT_REF)"; \
	node node_modules/@rbe/orgme-contract/bin/orgme-contract-check.mjs ../../shared/openapi.json
ifeq ($(value TOOLS),host)
CONTRACT_RUN = sh -c
else
CONTRACT_RUN = $(TOOL_RUN) $(NODE_IMAGE) sh -c
endif
# TOOL_RUN of tools.mk runs the image. This target needs the network and the token,
# so it replaces the --network none of make test-php.
contract-check: TOOL_RUN_ARGS = $(PODMAN_NET_ARGS) $(DEPS_TOKEN_ENV)

.PHONY: contract-check
contract-check: ## Check shared/openapi.json against the OrgMe subsystem contract. Needs DEPS_TOKEN
	@$(CONTRACT_RUN) '$(DEPS_GIT_AUTH); $(CONTRACT_CHECK)'

clean: ## Remove build/ and .gradle/
	rm -rf build .gradle

_setup:
	@set -eu; \
	$(GRADLE) --version; \
	$(GRADLE) -q :dependencies :webservice:dependencies :clients:client-java:dependencies :documentation:dependencies > /dev/null; \
	printf '# setup\n\nDependencies resolved into the Gradle cache. JDK 21 in Podman.\n' > build/summaries/setup.md

_build:
	@set -eu; \
	$(GRADLE) :webservice:bootJar :oxt:buildExtension; \
	mkdir -p build/dist; \
	jars=$$(ls webservice/build/libs/webservice-*.jar 2>/dev/null | grep -v -- '-plain.jar$$' || true); \
	test "$$(printf '%s\n' "$$jars" | grep -c .)" -eq 1; \
	cp "$$jars" build/dist/application.jar; \
	test -f oxt/Odisee/dist/Odisee.oxt; \
	cp oxt/Odisee/dist/Odisee.oxt build/dist/Odisee.oxt; \
	printf '# build\n\nJAR build/dist/application.jar\nExtension build/dist/Odisee.oxt\n' > build/summaries/build.md

_test:
	@set -eu; \
	$(GRADLE) :webservice:test :clients:client-java:test :oxt:test :test jacocoTestReport; \
	$(THIS_MAKE) --no-print-directory test-php; \
	printf '# test\n\nJUnit XML is under build/test-results/<project>. Coverage is in build/reports/jacoco.\n' > build/summaries/test.md

_test-java:
	@set -eu; \
	$(THIS_MAKE) --no-print-directory ensure-podman; \
	$(GRADLE_PODMAN) :clients:client-java:javaClientOfficeTest; \
	printf '# test-java\n\nJava client office proof.\n' > build/summaries/test-java.md
