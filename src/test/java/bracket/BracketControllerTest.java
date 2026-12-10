package bracket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;

class BracketControllerTest {

  private BracketController c;

  @BeforeEach
  void setUp() {
    c = new BracketController();
  }

  private static Map<String, String> params(String... kv) {
    Map<String, String> m = new HashMap<>();
    for (int i = 0; i < kv.length; i += 2) {
      m.put(kv[i], kv[i + 1]);
    }
    return m;
  }

  private Response post(String path, String... kv) {
    return c.handle("POST", path, params(kv));
  }

  private Response get() {
    return c.handle("GET", "/bracket", params());
  }

  private static void assertError(int status, String message, Response r) {
    assertEquals(status, r.status());
    assertEquals(Json.error(message), r.body());
  }

  // ---------- routing ----------

  @Test
  void unknownRouteIs404() {
    assertError(404, "Not found: GET /nope", c.handle("GET", "/nope", params()));
    assertError(404, "Not found: DELETE /bracket", c.handle("DELETE", "/bracket", params()));
    assertError(404, "Not found: GET /bracket/create",
        c.handle("GET", "/bracket/create", params()));
  }

  // ---------- GET /bracket ----------

  @Test
  void getBeforeCreateIs404() {
    assertError(404, "No bracket has been created", get());
  }

  @Test
  void getReturnsCurrentBracket() {
    post("/bracket/create", "size", "2");
    Response r = get();
    assertEquals(200, r.status());
    assertEquals(Bracket.create(2).toJson(), r.body());
  }

  // ---------- POST /bracket/create ----------

  @Test
  void createReturnsEmptyBracket() {
    Response r = post("/bracket/create", "size", "8");
    assertEquals(200, r.status());
    assertEquals(Bracket.create(8).toJson(), r.body());
  }

  @Test
  void createTrimsSize() {
    assertEquals(200, post("/bracket/create", "size", " 4 ").status());
  }

  @Test
  void createRejectsSecondBracket() {
    post("/bracket/create", "size", "4");
    assertError(400, "A bracket already exists; reset it first",
        post("/bracket/create", "size", "8"));
  }

  @Test
  void createRejectsMissingSize() {
    assertError(400, "Size is required", post("/bracket/create"));
    assertError(404, "No bracket has been created", get());
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', value = {
      "''            | Size is required",
      "'   '         | Size is required",
      "abc           | Size must be a whole number",
      "8.5           | Size must be a whole number",
      "-4            | Size must be a whole number",
      "1e3           | Size must be a whole number",
      "+8            | Size must be a whole number",
      "99999999999   | Size must be between 2 and 64",
      "0             | Size must be between 2 and 64",
      "1             | Size must be between 2 and 64",
      "128           | Size must be between 2 and 64",
      "6             | Size must be a power of 2",
  })
  void createRejectsBadSize(String size, String message) {
    assertError(400, message, post("/bracket/create", "size", size));
  }

  // ---------- POST /bracket/populate ----------

  @Test
  void populateBeforeCreateIs400() {
    assertError(400, "No bracket has been created", post("/bracket/populate", "names", "A\nB"));
  }

  @Test
  void populateReturnsPopulatedBracket() {
    post("/bracket/create", "size", "4");
    Response r = post("/bracket/populate", "names", "A\nB\nC");
    assertEquals(200, r.status());
    Bracket expected = Bracket.create(4);
    expected.populate("A\nB\nC");
    assertEquals(expected.toJson(), r.body());
  }

  @Test
  void populateRejectsWrongCount() {
    post("/bracket/create", "size", "4");
    assertError(400, "A bracket of size 4 needs 3 to 4 entrants, but got 2",
        post("/bracket/populate", "names", "A\nB"));
    assertError(400, "A bracket of size 4 needs 3 to 4 entrants, but got 5",
        post("/bracket/populate", "names", "A\nB\nC\nD\nE"));
  }

  @Test
  void populateRejectsMissingNames() {
    post("/bracket/create", "size", "4");
    assertError(400, "Names are required", post("/bracket/populate"));
  }

  @Test
  void populateRejectedAfterStart() {
    post("/bracket/create", "size", "2");
    post("/bracket/populate", "names", "A\nB");
    post("/bracket/winner", "participantId", "0");
    assertError(400, "Cannot change entrants after a winner has been chosen",
        post("/bracket/populate", "names", "C\nD"));
  }

  // ---------- POST /bracket/winner ----------

  @Test
  void winnerBeforeCreateIs400() {
    assertError(400, "No bracket has been created", post("/bracket/winner", "participantId", "0"));
  }

  @Test
  void winnerReturnsUpdatedBracket() {
    post("/bracket/create", "size", "2");
    post("/bracket/populate", "names", "A\nB");
    Response r = post("/bracket/winner", "participantId", " 1 ");
    assertEquals(200, r.status());
    assertTrue(r.body().contains("\"champion\":{\"id\":1,\"name\":\"B\""));
  }

  @ParameterizedTest
  @NullSource
  @CsvSource({"''", "abc", "-1", "1.0", "1234567890"})
  void winnerRejectsBadId(String id) {
    post("/bracket/create", "size", "2");
    post("/bracket/populate", "names", "A\nB");
    Map<String, String> p = new HashMap<>();
    p.put("participantId", id);
    assertError(400, "participantId must be a whole number",
        c.handle("POST", "/bracket/winner", p));
  }

  @Test
  void winnerRejectsUnknownAndInvalidMatches() {
    post("/bracket/create", "size", "4");
    post("/bracket/populate", "names", "A\nB\nC\nD");
    assertError(400, "No entrant with id 7", post("/bracket/winner", "participantId", "7"));
    post("/bracket/winner", "participantId", "0");
    assertError(400, "C has been eliminated", post("/bracket/winner", "participantId", "2"));
    assertError(400, "A does not have an opponent yet",
        post("/bracket/winner", "participantId", "0"));
  }

  // ---------- POST /bracket/reset ----------

  @Test
  void resetRemovesBracket() {
    post("/bracket/create", "size", "2");
    Response r = post("/bracket/reset");
    assertEquals(200, r.status());
    assertEquals("{\"reset\":true}", r.body());
    assertEquals(404, get().status());
    assertEquals(200, post("/bracket/create", "size", "4").status());
  }

  @Test
  void resetWithNoBracketIsOk() {
    assertEquals(200, post("/bracket/reset").status());
  }
}
