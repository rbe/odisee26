package org.odisee.client;

// id: ADR-0002
// id: ADR-0003

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

/**
 * The Hallo request through {@link OdiseeClient} against a local server. LibreOffice is the
 * container started by {@code :webservice:startLibreOffice}. Plain and gzip bodies both run here.
 * Two request files of {@code var/request} run with the templates of {@code var/template}. This
 * class is not part of the default test task.
 */
public class OdiseeClientLocalTest {

  private static final String USER = "odisee";

  private static String accessToken;

  private static com.sun.net.httpserver.HttpServer jwks;

  private static final String VALUE = "client-hallo";

  private static Path home;

  private static Path serverLog;

  private static Process server;

  private static String generateUrl;

  @BeforeClass
  public static void startLocalServer() throws Exception {
    home = Path.of(required("odisee.home"));
    final Path jar = Path.of(required("odisee.serverJar"));
    final int officePort = Integer.getInteger("odisee.libreoffice.port", 2002);
    serverLog = Path.of(System.getProperty("odisee.serverLog", "build/java-client-server.log"));
    if (!Files.isRegularFile(jar)) {
      fail("Server jar is missing: " + jar);
    }
    assertOfficeIsUp(officePort);
    prepareHome(officePort);
    final int httpPort = freePort();
    generateUrl = "http://127.0.0.1:" + httpPort + "/odisee/document/generate";
    Files.createDirectories(
        serverLog.getParent() == null ? Path.of("build") : serverLog.getParent());
    final ProcessBuilder builder =
        new ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-Xmx768m",
            "-Dspring.output.ansi.enabled=never",
            // LibreOffice runs in a container. A UNO connect through the published port can take
            // longer than the 500 ms that the server allows a local soffice.
            "-Dodisee.uno.recover.deadline.ms=10000",
            "-jar",
            jar.toString(),
            "--server.port=" + httpPort);
    builder.environment().put("ODISEE_HOME", home.toString());
    builder.environment().remove("ODISEE_BOOTSTRAP_USER");
    builder.environment().remove("ODISEE_BOOTSTRAP_PASSWORD");
    builder.environment().remove("ODISEE_VAR");
    builder.directory(home.toFile());
    builder.redirectErrorStream(true);
    builder.redirectOutput(ProcessBuilder.Redirect.appendTo(serverLog.toFile()));
    try {
      server = builder.start();
      waitUntilReady(httpPort);
    } catch (AssertionError | Exception e) {
      stopLocalServer();
      throw e;
    }
  }

  @AfterClass
  public static void stopLocalServer() {
    stopServer();
    if (jwks != null) {
      jwks.stop(0);
      jwks = null;
    }
  }

  @Test
  public void halloValueIsInThePdf() throws Exception {
    final OdiseeClient client = OdiseeClient.bearer(generateUrl, accessToken);
    client.createRequest("Letter", OutputFormat.PDF);
    client.setUserfield("Hallo", VALUE);

    final byte[] pdf = client.process(false);

    assertPdfContains(pdf, VALUE);
  }

  @Test
  public void compressedHalloValueIsInThePdf() throws Exception {
    final String value = "gzip-hallo";
    final OdiseeClient client = OdiseeClient.bearer(generateUrl, accessToken);
    client.createRequest("Letter", OutputFormat.PDF);
    client.setUserfield("Hallo", value);

    final byte[] pdf = client.process(true);

    assertPdfContains(pdf, value);
  }

  @Test
  public void halloOdiseeUserFieldIsInThePdf() throws Exception {
    final String value = "HalloFeld-pdf";
    final byte[] pdf = generate("HalloOdisee", OutputFormat.PDF, value);
    assertPdfContains(pdf, value);
  }

  @Test
  public void halloOdiseeUserFieldIsInTheDocx() throws Exception {
    final String value = "HalloFeld-docx";
    final byte[] docx = generate("HalloOdisee", OutputFormat.DOCX, value);
    assertDocxContains(docx, value);
  }

  @Test
  public void helloOdiseeRequestFileFillsTheFieldAndTheTableCell() throws Exception {
    final byte[] pdf = postRequestFile("test_21_HelloOdisee_single_pdfa.xml");

    assertPdfContains(pdf, "art of coding UG");
    assertPdfContains(pdf, "support@odisee.de");
  }

  @Test
  public void sectionTestRequestFileShowsOnlySection2() throws Exception {
    final byte[] pdf = postRequestFile("test_31_SectionTest.xml");

    final String text = pdfText(pdf);
    assertTrue(text, text.contains("START OF SECTION 2"));
    assertFalse(text, text.contains("START OF SECTION 1"));
    assertFalse(text, text.contains("START OF SECTION 3"));
  }

  @Test
  public void multipleRequestsFileReturnsTheDocumentOfTheLastRequest() throws Exception {
    final byte[] pdf = postRequest(clientRequestFile("test_HalloOdisee_multiple_pdf.xml"));

    final String text = pdfText(pdf);
    assertTrue(text, text.contains("Hallo Odisee 3"));
    assertFalse(text, text.contains("Hallo Odisee 1"));
  }

  @Test
  public void multipleMergeRequestsFileReturnsTheMergedPdfOfTheLastRequest() throws Exception {
    final byte[] plain = postRequest(clientRequestFile("test_HalloOdisee_multiple_pdf.xml"));
    final byte[] appendix = Files.readAllBytes(containerVar().resolve("merge/AGB.pdf"));

    final byte[] pdf = postRequest(clientRequestFile("test_HalloOdisee_multiple_merge_pdf.xml"));

    assertPdfContains(pdf, "Hallo Odisee 3");
    assertEquals(pageCount(plain) + pageCount(appendix), pageCount(pdf));
  }

  private static int pageCount(final byte[] pdf) throws IOException {
    try (PDDocument document = Loader.loadPDF(pdf)) {
      return document.getNumberOfPages();
    }
  }

  @Test
  public void imageTestRequestFileAddsTwoImages() throws Exception {
    final byte[] template =
        Files.readAllBytes(containerVar().resolve("template").resolve("ImageTest.ott"));

    final byte[] odt = postRequestFile("test_7_ImageTest_pdf.xml");

    assertEquals(imageCount(template) + 2, imageCount(odt));
  }

  @Test
  public void noCredentialsIs401AndWritesNoPdf() throws Exception {
    final Path output = home.resolve("var/user").resolve(USER).resolve("output");
    final Set<String> before = filesUnder(output);
    final OdiseeClient client = new OdiseeClient(generateUrl);
    client.createRequest("Letter", OutputFormat.PDF);
    client.setUserfield("Hallo", "should-not-land");

    try {
      final byte[] pdf = client.process(false);
      fail("expected HTTP 401, got " + pdf.length + " bytes");
    } catch (OdiseeClientException e) {
      assertEquals(e.getMessage(), 401, e.getHttpStatus());
    }
    assertEquals(before, filesUnder(output));
  }

  @Test
  public void theRootPathIsNotFound() throws Exception {
    assertNotFound(get("/"));
  }

  @Test
  public void anUnknownPathIsNotFound() throws Exception {
    assertNotFound(get("/no-such-path"));
  }

  /** No view file exists, so the servlet container writes its own page for status 404. */
  private static void assertNotFound(final HttpResponse<String> response) {
    assertEquals(response.body(), 404, response.statusCode());
    assertTrue(response.body(), response.body().contains("HTTP Status 404"));
  }

  /** A GET with the bearer token on a path below the context path of the service. */
  private static HttpResponse<String> get(final String path) throws Exception {
    final String base = generateUrl.substring(0, generateUrl.indexOf("/document/generate"));
    final HttpRequest request =
        HttpRequest.newBuilder(URI.create(base + path))
            .header("Authorization", "Bearer " + accessToken)
            .GET()
            .build();
    return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
  }

  private static byte[] generate(
      final String template, final OutputFormat format, final String value) {
    final OdiseeClient client = OdiseeClient.bearer(generateUrl, accessToken);
    client.createRequest(template, format);
    client.setUserfield("Hallo", value);
    return client.process(false);
  }

  private static byte[] postRequestFile(final String name) throws Exception {
    return postRequest(containerVar().resolve("request").resolve(name));
  }

  /** A sample request of the Java client. The PHP and VB.NET clients hold the same files. */
  private static Path clientRequestFile(final String name) {
    return Path.of("src/test/resources").resolve(name);
  }

  /**
   * The default client asks the server to change to HTTP/2 inside the first request. The server
   * answers such a request with status 413 when its body is larger than 4096 bytes.
   */
  private static final HttpClient HTTP_1_1 =
      HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

  private static byte[] postRequest(final Path file) throws Exception {
    final HttpRequest request =
        HttpRequest.newBuilder(URI.create(generateUrl))
            .header("Authorization", "Bearer " + accessToken)
            .header("Content-Type", "text/xml; charset=UTF-8")
            .POST(HttpRequest.BodyPublishers.ofFile(file))
            .build();
    final HttpResponse<byte[]> response =
        HTTP_1_1.send(request, HttpResponse.BodyHandlers.ofByteArray());
    assertEquals(
        new String(response.body(), StandardCharsets.UTF_8) + tail(serverLog),
        200,
        response.statusCode());
    return response.body();
  }

  private static Path containerVar() {
    return Path.of(required("odisee.containerVar"));
  }

  private static void assertDocxContains(final byte[] docx, final String value) throws IOException {
    assertTrue("DOCX is empty. " + tail(serverLog), docx != null && docx.length > 4);
    assertEquals('P', (char) docx[0]);
    assertEquals('K', (char) docx[1]);
    final StringBuilder text = new StringBuilder();
    try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(docx))) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        if (entry.getName().endsWith(".xml")) {
          text.append(
              new String(zip.readAllBytes(), StandardCharsets.UTF_8).replaceAll("<[^>]+>", ""));
        }
      }
    }
    assertTrue(text.toString(), text.toString().contains(value));
  }

  /** The number of images in the content of an OpenDocument file. */
  private static int imageCount(final byte[] document) throws IOException {
    try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(document))) {
      ZipEntry entry;
      while ((entry = zip.getNextEntry()) != null) {
        if (entry.getName().equals("content.xml")) {
          final String content = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
          return content.split("<draw:image", -1).length - 1;
        }
      }
    }
    fail("The document has no content.xml");
    return 0;
  }

  private static void assertPdfContains(final byte[] pdf, final String value) throws IOException {
    final String text = pdfText(pdf);
    assertTrue(text, text.contains(value));
  }

  private static String pdfText(final byte[] pdf) throws IOException {
    assertTrue("PDF is empty. " + tail(serverLog), pdf != null && pdf.length > 4);
    assertEquals('%', (char) pdf[0]);
    try (PDDocument document = Loader.loadPDF(pdf)) {
      return new PDFTextStripper().getText(document).replaceAll("[ \\t\\u00a0]+", " ");
    }
  }

  private static void prepareHome(final int officePort) throws Exception {
    Files.createDirectories(home.resolve("etc"));
    Files.writeString(
        home.resolve("etc/odiinst"),
        "odi1|127.0.0.1|" + officePort + "|/usr/lib/libreoffice||nologo|true\n");
    jwks = startJwks();
    final String issuer = "http://127.0.0.1:" + jwks.getAddress().getPort() + "/realms/odisee";
    Files.writeString(
        home.resolve("etc/oidc"),
        "# Odisee OpenID Connect. The server reads this file on use.\n"
            + "issuer "
            + issuer
            + "\n"
            + "audience odisee\n"
            + "ui-client odisee-ui\n");
    final Path userRoot = home.resolve("var/user").resolve(USER);
    Files.createDirectories(userRoot.resolve("template"));
    Files.createDirectories(userRoot.resolve("work"));
    Files.createDirectories(userRoot.resolve("output"));
    LetterTemplate.write(userRoot.resolve("template").resolve("Letter.ott"));
    for (final String template :
        List.of("HalloOdisee.ott", "HelloOdisee.ott", "ImageTest.ott", "SectionTest.ott")) {
      final Path source = containerVar().resolve("template").resolve(template);
      if (!Files.isRegularFile(source)) {
        fail("Template is missing: " + source);
      }
      Files.copy(
          source,
          userRoot.resolve("template").resolve(template),
          StandardCopyOption.REPLACE_EXISTING);
    }
    Files.createDirectories(userRoot.resolve("work/merge"));
    Files.copy(
        containerVar().resolve("merge/AGB.pdf"),
        userRoot.resolve("work/merge/AGB.pdf"),
        StandardCopyOption.REPLACE_EXISTING);
    accessToken = sign(issuer);
  }

  private static KeyPair keys;

  private static HttpServer startJwks() throws Exception {
    final KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    keys = generator.generateKeyPair();
    final RSAPublicKey publicKey = (RSAPublicKey) keys.getPublic();
    final String jwk =
        "{\"kty\":\"RSA\",\"kid\":\"odisee-test\",\"alg\":\"RS256\",\"use\":\"sig\","
            + "\"n\":\""
            + unsigned(publicKey.getModulus().toByteArray())
            + "\","
            + "\"e\":\""
            + unsigned(publicKey.getPublicExponent().toByteArray())
            + "\"}";
    final byte[] body = ("{\"keys\":[" + jwk + "]}").getBytes(StandardCharsets.UTF_8);
    final HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/realms/odisee/protocol/openid-connect/certs",
        exchange -> {
          exchange.getResponseHeaders().set("Content-Type", "application/json");
          exchange.sendResponseHeaders(200, body.length);
          exchange.getResponseBody().write(body);
          exchange.close();
        });
    server.start();
    return server;
  }

  private static String sign(final String issuer) throws Exception {
    final long now = System.currentTimeMillis() / 1000L;
    final String header =
        url(
            "{\"alg\":\"RS256\",\"kid\":\"odisee-test\",\"typ\":\"JWT\"}"
                .getBytes(StandardCharsets.UTF_8));
    final String payload =
        url(
            ("{\"iss\":\""
                    + issuer
                    + "\",\"aud\":\"odisee\",\"azp\":\""
                    + USER
                    + "\",\"client_id\":\""
                    + USER
                    + "\",\"preferred_username\":\"service-account-odisee\",\"iat\":"
                    + now
                    + ",\"exp\":"
                    + (now + 600)
                    + "}")
                .getBytes(StandardCharsets.UTF_8));
    final String input = header + "." + payload;
    final Signature signature = Signature.getInstance("SHA256withRSA");
    signature.initSign(keys.getPrivate());
    signature.update(input.getBytes(StandardCharsets.UTF_8));
    return input + "." + url(signature.sign());
  }

  private static String unsigned(final byte[] value) {
    final byte[] trimmed =
        value.length > 1 && value[0] == 0 ? Arrays.copyOfRange(value, 1, value.length) : value;
    return url(trimmed);
  }

  private static String url(final byte[] value) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
  }

  private static void assertOfficeIsUp(final int port) {
    try (Socket socket = new Socket()) {
      socket.connect(new InetSocketAddress("127.0.0.1", port), 2000);
    } catch (IOException e) {
      fail(
          "LibreOffice is not accepting connections on 127.0.0.1:"
              + port
              + ". Run ./gradlew :clients:client-java:javaClientOfficeTest");
    }
  }

  private static void waitUntilReady(final int httpPort) throws Exception {
    final URI ready = URI.create("http://127.0.0.1:" + httpPort + "/odisee/ready");
    final long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(180);
    while (System.nanoTime() < deadline) {
      if (!server.isAlive()) {
        fail("Server exited before /ready. " + tail(serverLog));
      }
      try {
        final HttpURLConnection connection = (HttpURLConnection) ready.toURL().openConnection();
        connection.setConnectTimeout(1000);
        connection.setReadTimeout(2000);
        final int status = connection.getResponseCode();
        connection.disconnect();
        if (status == 200) {
          return;
        }
      } catch (IOException ignored) {
        // The port is not open yet.
      }
      Thread.sleep(1000);
    }
    fail("Server did not answer GET /odisee/ready with 200. " + tail(serverLog));
  }

  private static void stopServer() {
    final Process process = server;
    server = null;
    if (process == null) {
      return;
    }
    process.destroy();
    try {
      if (!process.waitFor(20, TimeUnit.SECONDS)) {
        process.destroyForcibly();
        process.waitFor(5, TimeUnit.SECONDS);
      }
    } catch (InterruptedException e) {
      process.destroyForcibly();
      Thread.currentThread().interrupt();
    }
  }

  private static int freePort() throws IOException {
    try (ServerSocket socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    }
  }

  private static Set<String> filesUnder(final Path root) throws IOException {
    if (!Files.exists(root)) {
      return Set.of();
    }
    try (Stream<Path> stream = Files.walk(root)) {
      return stream
          .filter(Files::isRegularFile)
          .map(path -> root.relativize(path).toString())
          .collect(Collectors.toSet());
    }
  }

  private static String required(final String key) {
    final String value = System.getProperty(key);
    if (value == null || value.isBlank()) {
      throw new AssertionError(
          "Missing system property "
              + key
              + ". Run ./gradlew :clients:client-java:javaClientOfficeTest");
    }
    return value;
  }

  private static String tail(final Path log) throws IOException {
    if (log == null || !Files.isRegularFile(log)) {
      return "(no server log)";
    }
    final List<String> lines = Files.readAllLines(log, StandardCharsets.UTF_8);
    final int from = Math.max(0, lines.size() - 80);
    return String.join("\n", lines.subList(from, lines.size()));
  }
}
