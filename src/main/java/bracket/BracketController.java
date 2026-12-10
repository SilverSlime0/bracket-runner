package bracket;

import java.util.Map;
import java.util.Objects;

/**
 * Handles the app's HTTP requests without depending on any HTTP library, so the
 * request logic can be tested directly. It holds at most one bracket at a time.
 *
 * Routes:
 *   GET  /bracket                         200 with the bracket; 404 if none exists
 *   POST /bracket/create   size           200 with the new empty bracket
 *   POST /bracket/populate names          200 with the populated bracket
 *   POST /bracket/winner   participantId  200 with the updated bracket
 *   POST /bracket/reset                   200; removes the bracket
 *
 * Invalid input returns 400 with {"error": message}. Unknown routes return 404.
 */
public final class BracketController {

  // RI: none beyond `current` being a valid Bracket or null (no bracket yet).
  private Bracket current;

  /**
   * Handles one request.
   *
   * @param method the HTTP method, such as "GET"
   * @param path the request path, such as "/bracket/create"
   * @param params the request parameters (query string and form body)
   * @return the response to send
   * @requires method, path and params are not null
   * @modifies this (for POST routes)
   */
  public Response handle(String method, String path, Map<String, String> params) {
    Objects.requireNonNull(method, "method");
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(params, "params");
    try {
      return switch (method + " " + path) {
        case "GET /bracket" -> get();
        case "POST /bracket/create" -> create(params.get("size"));
        case "POST /bracket/populate" -> populate(params.get("names"));
        case "POST /bracket/winner" -> winner(params.get("participantId"));
        case "POST /bracket/reset" -> reset();
        default -> Response.error(404, "Not found: " + method + " " + path);
      };
    } catch (IllegalArgumentException | IllegalStateException e) {
      return Response.error(400, e.getMessage());
    }
  }

  private Response get() {
    if (current == null) {
      return Response.error(404, "No bracket has been created");
    }
    return Response.ok(current.toJson());
  }

  private Response create(String size) {
    if (current != null) {
      throw new IllegalStateException("A bracket already exists; reset it first");
    }
    current = Bracket.create(parseSize(size));
    return Response.ok(current.toJson());
  }

  private Response populate(String names) {
    requireBracket().populate(names);
    return Response.ok(current.toJson());
  }

  private Response winner(String participantId) {
    Bracket b = requireBracket();
    if (participantId == null || !participantId.strip().matches("\\d{1,9}")) {
      throw new IllegalArgumentException("participantId must be a whole number");
    }
    b.setWinner(Integer.parseInt(participantId.strip()));
    return Response.ok(b.toJson());
  }

  private Response reset() {
    current = null;
    return Response.ok("{\"reset\":true}");
  }

  private Bracket requireBracket() {
    if (current == null) {
      throw new IllegalStateException("No bracket has been created");
    }
    return current;
  }

  /**
   * Parses the size text the user typed. Checks the text itself; range and
   * power-of-2 checks are left to Bracket.create. The frontend's
   * validateSize applies the same rules with the same messages.
   *
   * @throws IllegalArgumentException if the text is missing, blank, not a whole
   *     number, or too large to be a valid size
   */
  static int parseSize(String text) {
    if (text == null || text.isBlank()) {
      throw new IllegalArgumentException("Size is required");
    }
    String s = text.strip();
    if (!s.matches("\\d+")) {
      throw new IllegalArgumentException("Size must be a whole number");
    }
    try {
      return Integer.parseInt(s);
    } catch (NumberFormatException e) {
      // digits only, so the only way to fail is overflow
      throw new IllegalArgumentException(
          "Size must be between " + Bracket.MIN_SIZE + " and " + Bracket.MAX_SIZE);
    }
  }
}
