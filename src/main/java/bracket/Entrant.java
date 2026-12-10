package bracket;

/**
 * An Entrant is a single participant in a single-elimination tournament.
 *
 * Abstract state:
 *   name:   the non-blank text the user typed for them.
 *   id:     a non-negative integer that identifies them uniquely within their
 *           bracket (names may repeat; ids may not).
 *   status: either active (still in the tournament) or eliminated (lost a match).
 *
 * The name and id never change. The status starts as active and can change
 * once, from active to eliminated; it never changes back.
 *
 * Entrants are mutable only through eliminate(). (id and name are immutable.)
 */
public final class Entrant {

  // Abstraction function:
  //   AF(this) = the entrant named this.name with id this.id, whose status is
  //              eliminated if this.eliminated is true, and active otherwise.
  //
  // Representation invariant:
  //   this.id >= 0
  //   this.name != null && !this.name.isBlank()
  //   (this.eliminated may go from false to true, but never from true to false)

  private final int id;
  private final String name;
  private boolean eliminated;

  /**
   * Creates a new, active entrant.
   *
   * @param id the entrant's id; the caller is responsible for making it unique
   *     within one bracket
   * @param name the entrant's display name
   * @throws IllegalArgumentException if id < 0, or if name is
   *     null or blank
   * @effects creates an entrant with the given id and name, and status active
   */
  public Entrant(int id, String name) {
    if (id < 0) {
      throw new IllegalArgumentException("Entrant id must be non-negative");
    }
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("Entrant name must not be blank");
    }
    this.id = id;
    this.name = name;
    this.eliminated = false;
  }

  /**
   * Returns this entrant's unique id.
   *
   * @return the id of this
   */
  public int getId() {
    return id;
  }

  /**
   * Returns this entrant's name.
   *
   * @return the name of this
   */
  public String getName() {
    return name;
  }

  /**
   * Reports whether this entrant has been knocked out of the tournament.
   *
   * @return true if the status of this is eliminated, false if it is active
   */
  public boolean isEliminated() {
    return eliminated;
  }

  /**
   * Marks this entrant as eliminated. Calling it on an entrant that is already
   * eliminated has no effect.
   *
   * @modifies this
   * @effects sets the status of this to eliminated
   */
  public void eliminate() {
    eliminated = true;
  }

  /**
   * Returns a JSON object describing this entrant, of the form
   * {"id":3,"name":"Ann","eliminated":false}.
   *
   * @return a JSON encoding of the abstract state of this
   */
  public String toJson() {
    return "{\"id\":" + id
        + ",\"name\":" + Json.quote(name)
        + ",\"eliminated\":" + eliminated + "}";
  }
}
