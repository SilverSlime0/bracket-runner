package bracket;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Serves the API under /bracket and the frontend's static files under /.
 * Run with java -cp target/classes bracket.Server [port]; the default
 * port is 8080.
 */
public final class Server {

  /** The port used when none is given on the command line. */
  public static final int DEFAULT_PORT = 8080;

  private Server() {
    // not instantiable
  }

  /**
   * Starts the program.
   *
   * @param args optionally, the port to listen on
   * @throws IOException if the server cannot bind to the port
   */
  public static void main(String[] args) throws IOException {
    HttpServer server = start(portFrom(args));
    System.out.println("Bracket Runner: http://localhost:" + server.getAddress().getPort());
  }

  /** Returns the port named in args, or DEFAULT_PORT if there is none. */
  static int portFrom(String[] args) {
    Objects.requireNonNull(args, "args");
    return args.length > 0 ? Integer.parseInt(args[0]) : DEFAULT_PORT;
  }

  /**
   * Starts a server with a new, empty BracketController.
   *
   * @param port the port to listen on, or 0 for any free port
   * @return the running server
   * @throws IOException if the server cannot bind to the port
   */
  public static HttpServer start(int port) throws IOException {
    BracketController controller = new BracketController();
    HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
    server.createContext("/bracket", ex -> handleApi(ex, controller));
    server.createContext("/", Server::handleStatic);
    server.start();
    return server;
  }

  private static void handleApi(HttpExchange ex, BracketController controller)
      throws IOException {
    Response r;
    try {
      Map<String, String> params = parseForm(ex.getRequestURI().getRawQuery());
      String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
      params.putAll(parseForm(body));
      r = controller.handle(ex.getRequestMethod(), ex.getRequestURI().getPath(), params);
    } catch (IllegalArgumentException e) {
      r = Response.error(400, "Malformed request parameters");
    }
    send(ex, r.status(), "application/json; charset=utf-8",
        r.body().getBytes(StandardCharsets.UTF_8));
  }

  private static void handleStatic(HttpExchange ex) throws IOException {
    String path = ex.getRequestURI().getPath();
    if (path.equals("/")) {
      path = "/index.html";
    }
    InputStream in = path.contains("..")
        ? null
        : Server.class.getResourceAsStream("/public" + path);
    if (in == null) {
      send(ex, 404, "text/plain; charset=utf-8",
          "Not found".getBytes(StandardCharsets.UTF_8));
      return;
    }
    String type = path.endsWith(".js")
        ? "text/javascript; charset=utf-8"
        : "text/html; charset=utf-8";
    try (in) {
      send(ex, 200, type, in.readAllBytes());
    }
  }

  private static void send(HttpExchange ex, int status, String type, byte[] body)
      throws IOException {
    ex.getResponseHeaders().set("Content-Type", type);
    ex.sendResponseHeaders(status, body.length);
    try (OutputStream out = ex.getResponseBody()) {
      out.write(body);
    }
  }

  /**
   * Parses application/x-www-form-urlencoded text, such as
   * a=1&b=hello+world. A key without '=' maps to "".
   *
   * @param s the text, or null
   * @return a mutable map of the decoded keys and values
   * @throws IllegalArgumentException if s has a malformed %-escape
   */
  static Map<String, String> parseForm(String s) {
    Map<String, String> map = new HashMap<>();
    if (s == null || s.isEmpty()) {
      return map;
    }
    for (String pair : s.split("&")) {
      int eq = pair.indexOf('=');
      String key = eq < 0 ? pair : pair.substring(0, eq);
      String value = eq < 0 ? "" : pair.substring(eq + 1);
      map.put(URLDecoder.decode(key, StandardCharsets.UTF_8),
          URLDecoder.decode(value, StandardCharsets.UTF_8));
    }
    return map;
  }
}
