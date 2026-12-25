# Odisee(R)

[www.odisee.de](http://www.odisee.de/)\
Make Your Documents Smile.

## Build, test, and package

Run `make help` for the local stack, the tests, and a GitHub image.

JDK 21, Gradle 8.14.5, and Grails 7.2.4. LibreOffice UNO is `org.libreoffice:libreoffice` 26.2.2 from Maven Central (the current 26.2 still line published there).

`make build` writes `build/dist/application.jar` (the Spring Boot JAR of the service) and `build/dist/Odisee.oxt` (the LibreOffice extension). The image holds these tested files. `make docs` renders the HTML documentation into `build/docs`. `make test-php` checks the PHP client. This build does not compile the Oracle and VB.NET clients.

CI is one workflow, `.github/workflows/ci.yml`. Each job checks out, moves artifacts, and calls `make`. `make setup` resolves dependencies. `make build` stages the boot JAR and the extension. `make test` runs the unit tests that do not start a container. `make integration` runs `make test-java` and `make test-office`, the LibreOffice proofs, in the `test` job, so they gate publish. `make docs` renders the HTML book. `make publish-container` publishes the image. `make report` is last.

Podman tasks are not part of `build`. They need a local Podman service. `make run` builds the service image (Ubuntu 26.04, OpenJDK 21, headless LibreOffice Writer, Calc, and Impress) and starts Odisee, MinIO, and Keycloak in the pod `odisee26-pod`. Odisee is on `https://127.0.0.1:8448`. MinIO and Keycloak are open only inside the pod. `:webservice:libreOfficeTest` builds the test image at `webservice/src/test/container/libreoffice`. `:webservice:minioTest` starts a throwaway MinIO and stores one object. `:webservice:test` does not start a container.

The publish and version rules are in [docs/pipeline-rules.md](docs/pipeline-rules.md). A published version has the shape `2.6.0-<run>`.

```bash
podman pull ghcr.io/rbe/odisee26:2.6.0-<run>
```

## Proxy

An HTTP proxy is optional.

Podman reads the environment:

```text
HTTP_PROXY=http://proxy.example.com:8888
HTTPS_PROXY=http://proxy.example.com:8888
NO_PROXY=localhost,example.com
```

Gradle reads `$HOME/.gradle/gradle.properties`:

```text
systemProp.http.proxyHost=proxy.example.com
systemProp.http.proxyPort=8888
systemProp.http.nonProxyHosts=localhost|127.0.0.1|example.com
systemProp.https.proxyHost=proxy.example.com
systemProp.https.proxyPort=8888
systemProp.https.nonProxyHosts=localhost|127.0.0.1|example.com
```

## Run the image

The delivery is the container image `ghcr.io/rbe/odisee26`. It holds LibreOffice, so the host needs only Podman. `make install` writes the launcher `~/.local/bin/odisee26`, or `$PREFIX/bin/odisee26`, that runs the image.

```bash
make install
odisee26
```

The image serves HTTPS only, on port 8443 inside and `https://127.0.0.1:8448/odisee` on the host, with a self-signed certificate. `ODISEE_HOME` is `/home/odisee` in the image, and `odictl` is on `PATH` there.

`make demo-data` copies two invoice templates of `webservice/src/test/demo` to `build/demo`, for a test without your own data. `make demo-data` of `rbe/finanzdesk` calls it for the demo data of OrgMe. The templates use the field names that OrgMe sends.

## Documentation

See [documentation/src/docs/asciidoc/Odisee.adoc](documentation/src/docs/asciidoc/Odisee.adoc). `make docs` renders the HTML book into `build/docs`, and CI uploads it as the artifact `docs`.

`POST /document/generate` accepts XML (`text/xml`, the default) and JSON (`application/json`).
The JSON shape is `webservice/src/main/resources/json/request.schema.json`.
Java, PHP, VB.NET, and Oracle clients can send JSON via `useJson()` / `use_json`.

## License

See [LICENSE](LICENSE).

## Copyright

Copyright (C) 2011-2019 art of coding UG (haftungsbeschränkt).
Copyright (C) 2005-2010 Informationssysteme Ralf Bensmann.

Nutzung unterliegt Lizenzbedingungen. Use is subject to license terms.

## Registered Trademark

[Deutsches Patent- und Markenamt, Nr. 30 2011 047 376.](http://register.dpma.de/DPMAregister/marke/register/3020110473765/DE)
