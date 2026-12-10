package bracket;

import java.util.Objects;

/**
 * An HTTP response to send back: a status code and a JSON body.
 *
 * @param status the HTTP status code
 * @param body the JSON response body; must not be null
 */
public record Response(int status, String body) {

  /** Creates a response with the given status and body. */
  public Response {
    Objects.requireNonNull(body, "body");
  }

  /** Returns a 200 response with the given body. */
  static Response ok(String body) {
    return new Response(200, body);
  }

  /** Returns a response with the given status and an {"error": message} body. */
  static Response error(int status, String message) {
    return new Response(status, Json.error(message));
  }
}
