package bracket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BracketTest {

  /** Returns n names "P0".."P(n-1)", one per line. */
  private static String names(int n) {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < n; i++) {
      sb.append("P").append(i).append('\n');
    }
    return sb.toString();
  }

  /** Returns the name in a slot, or null if empty. */
  private static String name(Bracket b, int round, int index) {
    Entrant e = b.getSlot(round, index);
    return e == null ? null : e.getName();
  }

  // ---------- create ----------

  @ParameterizedTest
  @ValueSource(ints = {2, 4, 8, 16, 32, 64})
  void createAcceptsPowersOfTwoInRange(int size) {
    Bracket b = Bracket.create(size);
    assertEquals(size, b.getSize());
    assertEquals(Integer.numberOfTrailingZeros(size), b.getRounds());
    assertFalse(b.isPopulated());
    assertFalse(b.isStarted());
    assertNull(b.getChampion());
    assertTrue(b.getEntrants().isEmpty());
  }

  @ParameterizedTest
  @ValueSource(ints = {Integer.MIN_VALUE, -4, 0, 1, 128, 256})
  void createRejectsOutOfRange(int size) {
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> Bracket.create(size));
    assertEquals("Size must be between 2 and 64", e.getMessage());
  }

  @ParameterizedTest
  @ValueSource(ints = {3, 6, 12, 63})
  void createRejectsNonPowersOfTwo(int size) {
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> Bracket.create(size));
    assertEquals("Size must be a power of 2", e.getMessage());
  }

  // ---------- populate ----------

  @Test
  void populateFullBracketHasNoByes() {
    Bracket b = Bracket.create(4);
    b.populate("A\nB\nC\nD");
    assertTrue(b.isPopulated());
    assertFalse(b.isStarted());
    // first half fill slot A of each match, second half fill slot B
    assertEquals("A", name(b, 0, 0));
    assertEquals("C", name(b, 0, 1));
    assertEquals("B", name(b, 0, 2));
    assertEquals("D", name(b, 0, 3));
    assertNull(b.getSlot(1, 0));
    assertNull(b.getSlot(1, 1));
  }

  @Test
  void populateAdvancesByes() {
    Bracket b = Bracket.create(8);
    b.populate(names(5)); // P0..P3 in slot A; P4 opposite P0; P1..P3 have byes
    assertEquals("P0", name(b, 0, 0));
    assertEquals("P4", name(b, 0, 1));
    for (int m = 1; m < 4; m++) {
      assertEquals("P" + m, name(b, 0, 2 * m));
      assertNull(b.getSlot(0, 2 * m + 1));
      assertEquals("P" + m, name(b, 1, m)); // advanced by the bye
    }
    assertNull(b.getSlot(1, 0)); // P0 vs P4 is still to be played
    assertFalse(b.isStarted()); // byes do not count as starting
  }

  @Test
  void populateAssignsIdsInOrder() {
    Bracket b = Bracket.create(2);
    b.populate("Ann\nAnn");
    List<Entrant> es = b.getEntrants();
    assertEquals(2, es.size());
    assertEquals(0, es.get(0).getId());
    assertEquals(1, es.get(1).getId());
    assertEquals("Ann", es.get(1).getName()); // duplicates allowed
    assertThrows(UnsupportedOperationException.class, () -> es.add(new Entrant(9, "X")));
  }

  @Test
  void populateTrimsAndSkipsBlankLinesWithAnyLineEnding() {
    Bracket b = Bracket.create(4);
    b.populate("\n  A  \r\n\r\n B\rC\n   \n");
    assertEquals(3, b.getEntrants().size());
    assertEquals("A", name(b, 0, 0));
    assertEquals("C", name(b, 0, 1));
    assertEquals("B", name(b, 0, 2));
  }

  @Test
  void populateRejectsTooFew() {
    Bracket b = Bracket.create(8);
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> b.populate(names(4)));
    assertEquals("A bracket of size 8 needs 5 to 8 entrants, but got 4", e.getMessage());
    assertThrows(IllegalArgumentException.class, () -> b.populate(""));
    assertFalse(b.isPopulated());
  }

  @Test
  void populateRejectsTooMany() {
    Bracket b = Bracket.create(8);
    assertThrows(IllegalArgumentException.class, () -> b.populate(names(9)));
    assertFalse(b.isPopulated());
  }

  @Test
  void populateRejectsNull() {
    assertThrows(IllegalArgumentException.class, () -> Bracket.create(2).populate(null));
  }

  @Test
  void populateCanBeRepeatedBeforeStart() {
    Bracket b = Bracket.create(4);
    b.populate("A\nB\nC"); // C... B has a bye into round 2
    b.populate("W\nX\nY\nZ");
    assertEquals(4, b.getEntrants().size());
    assertEquals("W", name(b, 0, 0));
    assertNull(b.getSlot(1, 1)); // the old bye was cleared
  }

  @Test
  void populateRejectedAfterStart() {
    Bracket b = Bracket.create(2);
    b.populate("A\nB");
    b.setWinner(0);
    assertThrows(IllegalStateException.class, () -> b.populate("C\nD"));
  }

  // ---------- setWinner ----------

  @Test
  void setWinnerAdvancesWinnerAndEliminatesLoser() {
    Bracket b = Bracket.create(4);
    b.populate("A\nB\nC\nD"); // matches: A(0) v C(2), B(1) v D(3)
    b.setWinner(2); // C wins from slot B (even index)
    assertTrue(b.isStarted());
    assertEquals("C", name(b, 1, 0));
    assertTrue(b.getEntrants().get(0).isEliminated());
    assertFalse(b.getEntrants().get(2).isEliminated());
    b.setWinner(1); // B wins from slot A (odd index)
    assertEquals("B", name(b, 1, 1));
    assertTrue(b.getEntrants().get(3).isEliminated());
    b.setWinner(2); // final
    assertEquals("C", b.getChampion().getName());
    assertSame(b.getChampion(), b.getSlot(2, 0));
    assertTrue(b.getEntrants().get(1).isEliminated());
  }

  @Test
  void setWinnerOnTwoPersonBracket() {
    Bracket b = Bracket.create(2);
    b.populate("A\nB");
    b.setWinner(1);
    assertEquals("B", b.getChampion().getName());
    assertTrue(b.getEntrants().get(0).isEliminated());
  }

  @Test
  void setWinnerRunsFullBracketWithByes() {
    Bracket b = Bracket.create(8);
    b.populate(names(5));
    b.setWinner(4); // P4 beats P0
    b.setWinner(4); // P4 beats P1 (who had a bye)
    b.setWinner(3); // P3 beats P2 (both had byes)
    b.setWinner(3); // final
    assertEquals("P3", b.getChampion().getName());
    for (int id = 0; id < 5; id++) {
      assertEquals(id != 3, b.getEntrants().get(id).isEliminated());
    }
  }

  @Test
  void setWinnerRejectsUnknownId() {
    Bracket b = Bracket.create(2);
    assertThrows(IllegalArgumentException.class, () -> b.setWinner(0)); // not populated
    b.populate("A\nB");
    IllegalArgumentException e =
        assertThrows(IllegalArgumentException.class, () -> b.setWinner(2));
    assertEquals("No entrant with id 2", e.getMessage());
    assertThrows(IllegalArgumentException.class, () -> b.setWinner(-1));
  }

  @Test
  void setWinnerRejectsChampion() {
    Bracket b = Bracket.create(2);
    b.populate("A\nB");
    b.setWinner(0);
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> b.setWinner(0));
    assertEquals("A is already the champion", e.getMessage());
  }

  @Test
  void setWinnerRejectsEliminatedEntrant() {
    Bracket b = Bracket.create(4);
    b.populate("A\nB\nC\nD");
    b.setWinner(0);
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> b.setWinner(2));
    assertEquals("C has been eliminated", e.getMessage());
    assertEquals("A", name(b, 1, 0)); // unchanged
  }

  @Test
  void setWinnerRejectsWhenOpponentUndecided() {
    Bracket b = Bracket.create(4);
    b.populate("A\nB\nC\nD");
    b.setWinner(0); // A is in round 2, but B v D is not decided
    IllegalStateException e = assertThrows(IllegalStateException.class, () -> b.setWinner(0));
    assertEquals("A does not have an opponent yet", e.getMessage());
    assertNull(b.getChampion());
  }

  @Test
  void setWinnerRejectsByeEntrantBeforeOpponentKnown() {
    Bracket b = Bracket.create(4);
    b.populate("A\nB\nC"); // B has a bye
    assertThrows(IllegalStateException.class, () -> b.setWinner(1));
    assertFalse(b.isStarted());
  }

  // ---------- getSlot ----------

  @Test
  void getSlotRejectsOutOfRange() {
    Bracket b = Bracket.create(4);
    assertThrows(IllegalArgumentException.class, () -> b.getSlot(-1, 0));
    assertThrows(IllegalArgumentException.class, () -> b.getSlot(3, 0));
    assertThrows(IllegalArgumentException.class, () -> b.getSlot(0, -1));
    assertThrows(IllegalArgumentException.class, () -> b.getSlot(0, 4));
    assertThrows(IllegalArgumentException.class, () -> b.getSlot(2, 1));
    assertNull(b.getSlot(2, 0));
    assertNull(b.getSlot(0, 3));
  }

  // ---------- toJson ----------

  @Test
  void toJsonEmptyBracket() {
    assertEquals(
        "{\"size\":2,\"populated\":false,\"started\":false,\"champion\":null,"
            + "\"rounds\":[[{\"a\":null,\"b\":null,\"winner\":null}]]}",
        Bracket.create(2).toJson());
  }

  @Test
  void toJsonPopulatedWithBye() {
    Bracket b = Bracket.create(4);
    b.populate("A\nB\nC");
    String a = "{\"id\":0,\"name\":\"A\",\"eliminated\":false}";
    String bb = "{\"id\":1,\"name\":\"B\",\"eliminated\":false}";
    String c = "{\"id\":2,\"name\":\"C\",\"eliminated\":false}";
    assertEquals(
        "{\"size\":4,\"populated\":true,\"started\":false,\"champion\":null,\"rounds\":["
            + "[{\"a\":" + a + ",\"b\":" + c + ",\"winner\":null},"
            + "{\"a\":" + bb + ",\"b\":null,\"winner\":1}],"
            + "[{\"a\":null,\"b\":" + bb + ",\"winner\":null}]]}",
        b.toJson());
  }

  @Test
  void toJsonFinishedBracket() {
    Bracket b = Bracket.create(2);
    b.populate("A\nB");
    b.setWinner(0);
    String a = "{\"id\":0,\"name\":\"A\",\"eliminated\":false}";
    String bb = "{\"id\":1,\"name\":\"B\",\"eliminated\":true}";
    assertEquals(
        "{\"size\":2,\"populated\":true,\"started\":true,\"champion\":" + a + ",\"rounds\":["
            + "[{\"a\":" + a + ",\"b\":" + bb + ",\"winner\":0}]]}",
        b.toJson());
  }

  // ---------- checkRep ----------

  @Test
  void checkRepDetectsBrokenInvariant() {
    assumeTrue(Boolean.getBoolean("slowChecks"), "needs -DslowChecks=true");
    Bracket b = Bracket.create(2);
    b.populate("A\nB");
    b.getEntrants().get(0).eliminate(); // eliminated without losing a match
    assertThrows(AssertionError.class, () -> b.setWinner(0));
  }
}
