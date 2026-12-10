package bracket;

import java.util.Objects;

/** Small helpers for writing JSON by hand, so the backend needs no libraries. */
final class Json {

  private Json() {
    // not instantiable
  }

  /**
   * Returns s as a JSON string literal, including the surrounding quotes.
   *
   * @param s the text to encode; must not be null
   * @return a JSON string literal whose value is s
   */
  static String quote(String s) {
    Objects.requireNonNull(s, "s");
    StringBuilder out = new StringBuilder(s.length() + 2).append('"');
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '"' -> out.append("\\\"");
        case '\\' -> out.append("\\\\");
        case '\n' -> out.append("\\n");
        case '\r' -> out.append("\\r");
        case '\t' -> out.append("\\t");
        default -> {
          if (c < 0x20) {
            out.append(String.format("\\u%04x", (int) c));
          } else {
            out.append(c);
          }
        }
      }
    }
    return out.append('"').toString();
  }

  /**
   * Returns a JSON object with a single "error" field.
   *
   * @param message the error message; must not be null
   * @return {"error":"message"}, with message quoted and escaped
   */
  static String error(String message) {
    Objects.requireNonNull(message, "message");
    return "{\"error\":" + quote(message) + "}";
  }
}
