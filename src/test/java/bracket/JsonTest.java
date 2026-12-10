package bracket;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class JsonTest {

  @Test
  void quotesPlainText() {
    assertEquals("\"Ann\"", Json.quote("Ann"));
    assertEquals("\"\"", Json.quote(""));
  }

  @Test
  void escapesSpecialCharacters() {
    assertEquals("\"\\\" \\\\ \\n \\r \\t\"", Json.quote("\" \\ \n \r \t"));
  }

  @Test
  void escapesOtherControlCharacters() {
    assertEquals("\"a\\u0001b\\u001f\"", Json.quote("a\u0001b\u001f"));
  }

  @Test
  void keepsNonAsciiText() {
    assertEquals("\"Zoë 🏆\"", Json.quote("Zoë 🏆"));
  }

  @Test
  void errorWrapsMessage() {
    assertEquals("{\"error\":\"bad \\\"x\\\"\"}", Json.error("bad \"x\""));
  }
}
