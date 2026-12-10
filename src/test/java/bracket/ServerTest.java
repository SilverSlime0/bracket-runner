package bracket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ServerTest {

  private HttpServer server;
  private String base;
  private final HttpClient client = HttpClient.newHttpClient();

  @BeforeEach
  void start() throws IOException {
    server = Server.start(0);
    base = "http://localhost:" + server.getAddress().getPort();
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  private HttpResponse<String> get(String path) throws Exception {
    return client.send(HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
        HttpResponse.BodyHandlers.ofString());
  }

  private HttpResponse<String> post(String path, String form) throws Exception {
    return client.send(HttpRequest.newBuilder(URI.create(base + path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build(),
        HttpResponse.BodyHandlers.ofString());
  }

  // ---------- static files ----------

  @Test
  void servesIndexAtRoot() throws Exception {
    HttpResponse<String> r = get("/");
    assertEquals(200, r.statusCode());
    assertTrue(r.headers().firstValue("Content-Type").orElseThrow().startsWith("text/html"));
    assertTrue(r.body().contains("Bracket Runner"));
  }

  @Test
  void servesIndexByName() throws Exception {
    assertEquals(200, get("/index.html").statusCode());
  }

  @Test
  void servesJavaScript() throws Exception {
    HttpResponse<String> r = get("/app.js");
    assertEquals(200, r.statusCode());
    assertTrue(r.headers().firstValue("Content-Type").orElseThrow()
        .startsWith("text/javascript"));
  }

  @Test
  void missingFileIs404() throws Exception {
    assertEquals(404, get("/nope.html").statusCode());
  }

  @Test
  void pathTraversalIs404() throws Exception {
    // %2F decodes to '/', so the server sees "/../bracket/Server.class"
    assertEquals(404, get("/..%2Fbracket%2FServer.class").statusCode());
  }

  // ---------- API ----------

  @Test
  void fullFlowOverHttp() throws Exception {
    assertEquals(404, get("/bracket").statusCode());

    HttpResponse<String> r = post("/bracket/create", "size=2");
    assertEquals(200, r.statusCode());
    assertTrue(r.headers().firstValue("Content-Type").orElseThrow()
        .startsWith("application/json"));

    r = post("/bracket/populate", "names=Ann+Lee%0AZo%C3%AB");
    assertEquals(200, r.statusCode());
    assertTrue(r.body().contains("\"name\":\"Ann Lee\""));
    assertTrue(r.body().contains("\"name\":\"Zoë\""));

    r = post("/bracket/winner", "participantId=1");
    assertEquals(200, r.statusCode());
    assertTrue(r.body().contains("\"champion\":{\"id\":1"));

    assertEquals(200, get("/bracket").statusCode());
    assertEquals(200, post("/bracket/reset", "").statusCode());
  }

  @Test
  void queryStringParamsWork() throws Exception {
    assertEquals(200, post("/bracket/create?size=4", "").statusCode());
  }

  @Test
  void errorsAreJson() throws Exception {
    HttpResponse<String> r = post("/bracket/create", "size=6");
    assertEquals(400, r.statusCode());
    assertEquals("{\"error\":\"Size must be a power of 2\"}", r.body());
  }

  @Test
  void malformedEscapeIs400() throws Exception {
    HttpResponse<String> r = post("/bracket/create", "size=%zz");
    assertEquals(400, r.statusCode());
    assertEquals("{\"error\":\"Malformed request parameters\"}", r.body());
  }

  // ---------- helpers ----------

  @Test
  void parseFormHandlesEdgeCases() {
    assertEquals(Map.of(), Server.parseForm(null));
    assertEquals(Map.of(), Server.parseForm(""));
    assertEquals(Map.of(), Server.parseForm("&")); // zero loop iterations
    assertEquals(Map.of("a", "1", "b", "x y", "flag", ""), Server.parseForm("a=1&b=x+y&flag"));
    assertEquals(Map.of("k", "a=b"), Server.parseForm("k=a=b"));
    assertThrows(IllegalArgumentException.class, () -> Server.parseForm("a=%"));
  }

  @Test
  void portFromArgs() {
    assertEquals(Server.DEFAULT_PORT, Server.portFrom(new String[0]));
    assertEquals(9000, Server.portFrom(new String[] {"9000"}));
  }

  @Test
  void mainStartsServerAndPrintsUrl() throws Exception {
    PrintStream original = System.out;
    ByteArrayOutputStream captured = new ByteArrayOutputStream();
    System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
    try {
      Server.main(new String[] {"0"}); // any free port; the server thread is left running
    } finally {
      System.setOut(original);
    }
    assertTrue(captured.toString(StandardCharsets.UTF_8)
        .startsWith("Bracket Runner: http://localhost:"));
  }
}
