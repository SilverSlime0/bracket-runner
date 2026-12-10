package bracket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class EntrantTest {

  @Test
  void newEntrantHasIdNameAndIsActive() {
    Entrant e = new Entrant(3, "Ann");
    assertEquals(3, e.getId());
    assertEquals("Ann", e.getName());
    assertFalse(e.isEliminated());
  }

  @Test
  void idZeroIsAllowed() {
    assertEquals(0, new Entrant(0, "Ann").getId());
  }

  @Test
  void eliminateIsPermanentAndIdempotent() {
    Entrant e = new Entrant(0, "Ann");
    e.eliminate();
    assertTrue(e.isEliminated());
    e.eliminate();
    assertTrue(e.isEliminated());
  }

  @Test
  void rejectsNegativeId() {
    assertThrows(IllegalArgumentException.class, () -> new Entrant(-1, "Ann"));
  }

  @Test
  void rejectsNullName() {
    assertThrows(IllegalArgumentException.class, () -> new Entrant(0, null));
  }

  @Test
  void rejectsBlankName() {
    assertThrows(IllegalArgumentException.class, () -> new Entrant(0, ""));
    assertThrows(IllegalArgumentException.class, () -> new Entrant(0, "  \t"));
  }

  @Test
  void toJsonEncodesState() {
    Entrant e = new Entrant(2, "Bo \"B\"");
    assertEquals("{\"id\":2,\"name\":\"Bo \\\"B\\\"\",\"eliminated\":false}", e.toJson());
    e.eliminate();
    assertEquals("{\"id\":2,\"name\":\"Bo \\\"B\\\"\",\"eliminated\":true}", e.toJson());
  }
}
