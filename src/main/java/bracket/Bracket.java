package bracket;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A Bracket is a single-elimination tournament with a fixed number of first-round
 * slots, together with the entrants placed in it and the results decided so far.
 *
 * Abstract state:
 *   size:     the number of first-round slots, a power of 2 between MIN_SIZE
 *             and MAX_SIZE. The tournament therefore has log2(size) rounds.
 *   slots:    round r (0 = first round) has size / 2^r slots, and each slot is
 *             either empty or holds one entrant. Slots 2k and 2k + 1 of a round
 *             form match k of that round, and the winner of that match fills
 *             slot k of round r + 1. One extra slot after the last round holds
 *             the champion.
 *   entrants: the entrants placed in the bracket, with ids 0 .. n-1 in the
 *             order their names were given.
 *   started:  whether a user has chosen a winner yet. Before that, the bracket
 *             may be repopulated.
 *
 * Viewed as a tree, each slot is a node, the first-round
 * slots are the leaves, the champion slot is the root, every internal node has
 * exactly two children, and a winner is copied from a child into its parent.
 *
 * Byes:
 *   A bracket of size s holds between s/2 + 1 and s entrants. Entrants
 *   0 .. s/2 - 1 take the first slot of each first-round match, and the rest
 *   take the second slot of matches 0, 1, 2, ... So every first-round match has
 *   at least one entrant, and a match whose second slot is empty is a bye: its
 *   entrant advances to round 2 automatically when the bracket is populated.
 *
 * Lifecycle:
 *   create makes an empty bracket. populate places entrants. setWinner is then
 *   called once per match until a champion is decided.
 */
public final class Bracket {

  /** The smallest allowed bracket size. */
  public static final int MIN_SIZE = 2;

  /** The largest allowed bracket size. */
  public static final int MAX_SIZE = 64;

  // Representation: the tree is stored as an array, heap style.
  //   nodes[0] is the root (the champion slot).
  //   The children of nodes[i] are nodes[2i + 1] and nodes[2i + 2],
  //   so the parent of nodes[i] (i > 0) is nodes[(i - 1) / 2].
  //   Round r's slots are the contiguous range nodes[size/2^r - 1 .. size/2^(r-1) - 2],
  //   so the first-round slots (the leaves) are nodes[size - 1 .. 2*size - 2].
  //
  // Abstraction function:
  //   AF(this) = a bracket where
  //     size        = this.size
  //     slot i of round r holds this.nodes[(size >> r) - 1 + i]  (null = empty)
  //     champion    = this.nodes[0]
  //     entrants    = the values of this.byId, in id order
  //     started     = this.started
  //
  // Representation invariant:
  //   MIN_SIZE <= size <= MAX_SIZE, and size is a power of 2
  //   nodes != null && nodes.length == 2 * size - 1
  //   byId != null, and byId maps each id to the entrant with that id
  //   byId is empty, or size/2 < byId.size() <= size and its keys are 0 .. byId.size()-1
  //   every non-null nodes[i] is a value of byId
  //   every entrant in byId appears in exactly one leaf
  //   for each internal i: nodes[i] is null, or nodes[i] == nodes[2i+1],
  //                        or nodes[i] == nodes[2i+2]
  //   for each first-round match, at least one of its two leaves is non-null
  //     (when byId is non-empty)
  //   an entrant is eliminated iff it is the non-null child of some decided internal
  //     node whose value is the other child
  //   started implies byId is non-empty
  //
  // checkRep() checks the invariant when slowChecks is on.

  // Whether checkRep() runs. Off by default; turn on with -DslowChecks=true.
  // The Maven build turns it on for the tests.
  private static final boolean slowChecks = Boolean.getBoolean("slowChecks");

  private final int size;
  private final Entrant[] nodes;
  private final Map<Integer, Entrant> byId;
  private boolean started;

  /**
   * Creates an empty bracket of the given size.
   *
   * @requires size is a valid bracket size
   */
  private Bracket(int size) {
    requireValidSize(size);
    this.size = size;
    this.nodes = new Entrant[2 * size - 1];
    this.byId = new LinkedHashMap<>();
    this.started = false;
    checkRep();
  }

  /**
   * Checks the representation invariant if slowChecks is on; otherwise does nothing.
   *
   * @throws AssertionError if slowChecks is on and the invariant does not hold
   */
  @ExcludeFromCoverageGenerated
  private void checkRep() {
    if (!slowChecks) {
      return;
    }
    requireValidSize(size);
    check(nodes != null && nodes.length == 2 * size - 1, "nodes must have 2 * size - 1 elements");
    check(byId != null, "byId must not be null");

    int n = byId.size();
    check(n == 0 || (n > size / 2 && n <= size), "wrong number of entrants");
    check(!started || n > 0, "a started bracket must have entrants");
    // given the number of keys, finding each of 0 .. n-1 means there are no others
    for (int id = 0; id < n; id++) {
      Entrant e = byId.get(id);
      check(e != null && e.getId() == id, "byId must map each id to its entrant");
    }
    for (Entrant e : nodes) {
      check(e == null || byId.get(e.getId()) == e, "every node must be an entrant in byId");
    }

    int[] leafCount = new int[n];
    for (int i = size - 1; i < nodes.length; i++) {
      if (nodes[i] != null) {
        leafCount[nodes[i].getId()]++;
      }
    }

    boolean[] lost = new boolean[n];
    for (int i = 0; i < size - 1; i++) {
      Entrant a = nodes[2 * i + 1];
      Entrant b = nodes[2 * i + 2];
      Entrant winner = nodes[i];
      boolean firstRound = 2 * i + 1 >= size - 1;
      check(!firstRound || n == 0 || a != null || b != null,
          "a first-round match must have an entrant");
      if (winner != null) {
        check(winner == a || winner == b, "a winner must come from its match");
        Entrant loser = winner == a ? b : a;
        if (loser != null) {
          lost[loser.getId()] = true;
        }
      }
    }

    for (int id = 0; id < n; id++) {
      check(leafCount[id] == 1, "every entrant must be in exactly one leaf");
      check(byId.get(id).isEliminated() == lost[id],
          "an entrant must be eliminated iff they lost a match");
    }
  }

  /** Throws an AssertionError with the given message if condition is false. */
  @ExcludeFromCoverageGenerated
  private static void check(boolean condition, String message) {
    if (!condition) {
      throw new AssertionError(message);
    }
  }

  /**
   * Creates a new, empty bracket.
   *
   * @param size the number of first-round slots
   * @return a bracket with the given size, no entrants, and started = false
   * @throws IllegalArgumentException if size < MIN_SIZE, size > MAX_SIZE,
   *     or size is not a power of 2
   */
  public static Bracket create(int size) {
    if (size < MIN_SIZE || size > MAX_SIZE) {
      throw new IllegalArgumentException(
          "Size must be between " + MIN_SIZE + " and " + MAX_SIZE);
    }
    if ((size & (size - 1)) != 0) {
      throw new IllegalArgumentException("Size must be a power of 2");
    }
    return new Bracket(size);
  }

  /**
   * Places entrants into the bracket, replacing any entrants placed earlier, and
   * advances every entrant who has a first-round bye.
   *
   * names has one name per line. Lines may end with \n,
   * \r\n or \r. Each line is trimmed, and blank lines are ignored.
   * Duplicate names are allowed; each becomes a separate entrant.
   *
   * @param names the entrants' names, one per line
   * @throws IllegalArgumentException if names is null, or the number of
   *     names is not between size/2 + 1 and size, inclusive
   * @throws IllegalStateException if this has started (a winner has been chosen)
   * @modifies this
   * @effects entrants = the names, with ids 0 .. n-1 in the order given;
   *     all slots are cleared, then the entrants are placed in the first round as
   *     described in the class comment, and each bye winner is copied to round 2
   */
  public void populate(String names) {
    checkRep();
    if (started) {
      throw new IllegalStateException(
          "Cannot change entrants after a winner has been chosen");
    }
    if (names == null) {
      throw new IllegalArgumentException("Names are required");
    }
    List<String> list = new ArrayList<>();
    for (String line : names.split("\\R")) {
      String name = line.strip();
      if (!name.isEmpty()) {
        list.add(name);
      }
    }
    int half = size / 2;
    if (list.size() <= half || list.size() > size) {
      throw new IllegalArgumentException("A bracket of size " + size + " needs "
          + (half + 1) + " to " + size + " entrants, but got " + list.size());
    }

    Arrays.fill(nodes, null);
    byId.clear();
    int firstLeaf = size - 1;
    for (int id = 0; id < list.size(); id++) {
      Entrant e = new Entrant(id, list.get(id));
      byId.put(id, e);
      // first `half` entrants take slot A of matches 0..half-1; the rest take slot B
      int leaf = id < half ? firstLeaf + 2 * id : firstLeaf + 2 * (id - half) + 1;
      nodes[leaf] = e;
    }
    // byes: a first-round match whose slot B is empty sends slot A straight through
    for (int match = 0; match < half; match++) {
      int a = firstLeaf + 2 * match;
      if (nodes[a + 1] == null) {
        nodes[parent(a)] = nodes[a];
      }
    }
    checkRep();
  }

  /**
   * Records that the given entrant won their current match: copies them into the
   * next round's slot and eliminates their opponent.
   *
   * An entrant's current match is the one containing the latest-round slot
   * they occupy. It can be decided only if both of its slots are filled and the
   * next round's slot is still empty.
   *
   * @param participantId the id of the winning entrant
   * @throws IllegalArgumentException if no entrant in this has that id
   * @throws IllegalStateException if the entrant is already the champion, has been
   *     eliminated, or does not have an opponent yet
   * @modifies this, the opponent entrant
   * @effects the slot after the entrant's current match holds the entrant;
   *     the opponent is eliminated; started = true
   */
  public void setWinner(int participantId) {
    checkRep();
    Entrant winner = byId.get(participantId);
    if (winner == null) {
      throw new IllegalArgumentException("No entrant with id " + participantId);
    }
    int pos = currentPosition(winner);
    if (pos == 0) {
      throw new IllegalStateException(winner.getName() + " is already the champion");
    }
    if (nodes[parent(pos)] != null) {
      // the next slot is filled, but not by `winner` (pos is its latest slot),
      // so the opponent already won this match
      throw new IllegalStateException(winner.getName() + " has been eliminated");
    }
    Entrant opponent = nodes[sibling(pos)];
    if (opponent == null) {
      throw new IllegalStateException(winner.getName() + " does not have an opponent yet");
    }
    nodes[parent(pos)] = winner;
    opponent.eliminate();
    started = true;
    checkRep();
  }

  /**
   * Returns the number of first-round slots.
   *
   * @return size
   */
  public int getSize() {
    return size;
  }

  /**
   * Returns the number of rounds, log2(size).
   *
   * @return the number of rounds in this
   */
  public int getRounds() {
    return Integer.numberOfTrailingZeros(size);
  }

  /**
   * Reports whether entrants have been placed.
   *
   * @return true if this has at least one entrant
   */
  public boolean isPopulated() {
    return !byId.isEmpty();
  }

  /**
   * Reports whether a winner has been chosen with setWinner. Byes do not
   * count.
   *
   * @return started
   */
  public boolean isStarted() {
    return started;
  }

  /**
   * Returns the entrants in id order.
   *
   * @return an unmodifiable list of the entrants of this, where element i has id i
   */
  public List<Entrant> getEntrants() {
    return Collections.unmodifiableList(new ArrayList<>(byId.values()));
  }

  /**
   * Returns the entrant in a slot.
   *
   * @param round the round, from 0 (first round) to getRounds(), where
   *     getRounds() means the champion slot
   * @param index the slot within that round, from 0 to size / 2^round - 1
   * @return the entrant in that slot, or null if it is empty
   * @throws IllegalArgumentException if round or index is out of range
   */
  public Entrant getSlot(int round, int index) {
    if (round < 0 || round > getRounds()) {
      throw new IllegalArgumentException("No round " + round);
    }
    int slots = size >> round;
    if (index < 0 || index >= slots) {
      throw new IllegalArgumentException("No slot " + index + " in round " + round);
    }
    return nodes[slots - 1 + index];
  }

  /**
   * Returns the champion.
   *
   * @return the entrant in the champion slot, or null if the final is undecided
   */
  public Entrant getChampion() {
    return nodes[0];
  }

  /**
   * Returns a JSON encoding of this bracket for the frontend:
   *
   *   {"size":4,"populated":true,"started":false,"champion":null,
   *    "rounds":[[{"a":ENTRANT,"b":ENTRANT,"winner":ID}, ...], ...]}
   *
   * rounds[r][k] is match k of round r. a and b are its two slots, each an
   * entrant object (see Entrant.toJson) or null if empty. winner is the id of
   * the entrant in the next round's slot, or null if the match is undecided.
   * champion is an entrant object or null.
   *
   * @return a JSON encoding of the abstract state of this
   */
  public String toJson() {
    StringBuilder out = new StringBuilder();
    out.append("{\"size\":").append(size)
        .append(",\"populated\":").append(isPopulated())
        .append(",\"started\":").append(started)
        .append(",\"champion\":").append(entrantJson(nodes[0]))
        .append(",\"rounds\":[");
    for (int r = 0; r < getRounds(); r++) {
      if (r > 0) {
        out.append(',');
      }
      out.append('[');
      int slots = size >> r;
      for (int match = 0; match < slots / 2; match++) {
        if (match > 0) {
          out.append(',');
        }
        int a = slots - 1 + 2 * match;
        Entrant w = nodes[parent(a)];
        out.append("{\"a\":").append(entrantJson(nodes[a]))
            .append(",\"b\":").append(entrantJson(nodes[a + 1]))
            .append(",\"winner\":").append(w == null ? "null" : String.valueOf(w.getId()))
            .append('}');
      }
      out.append(']');
    }
    return out.append("]}").toString();
  }

  /** Returns e's JSON, or "null" if e is null. */
  private static String entrantJson(Entrant e) {
    return e == null ? "null" : e.toJson();
  }

  /**
   * Returns the index of the latest-round slot holding e. Winners are copied
   * toward the root, so this is the smallest index holding e.
   *
   * @requires e is an entrant of this (so it is in some leaf)
   */
  private int currentPosition(Entrant e) {
    requireEntrant(e);
    int i = 0;
    while (nodes[i] != e) {
      i++;
    }
    return i;
  }

  /** Index of the parent of node i. Requires i > 0. */
  private static int parent(int i) {
    requireNotRoot(i);
    return (i - 1) / 2;
  }

  /** Index of the other child of i's parent. Requires i > 0. */
  private static int sibling(int i) {
    requireNotRoot(i);
    return i % 2 == 1 ? i + 1 : i - 1;
  }

  // Precondition checks for the private methods above. They are cheap (they do not raise
  // the average time or space complexity of the method they guard), so they always
  // run. They throw AssertionError because a failure is a bug in this class, and
  // BracketController would report an IllegalArgumentException as the user's mistake.

  /** Throws an AssertionError if size is not a valid bracket size. */
  @ExcludeFromCoverageGenerated
  private static void requireValidSize(int size) {
    check(size >= MIN_SIZE && size <= MAX_SIZE && (size & (size - 1)) == 0,
        "Invalid bracket size " + size);
  }

  /** Throws an AssertionError if e is not an entrant of this. */
  @ExcludeFromCoverageGenerated
  private void requireEntrant(Entrant e) {
    check(e != null && byId.get(e.getId()) == e, "Not an entrant of this bracket");
  }

  /** Throws an AssertionError if i is not the index of a node with a parent. */
  @ExcludeFromCoverageGenerated
  private static void requireNotRoot(int i) {
    check(i > 0, "Node " + i + " has no parent");
  }
}
