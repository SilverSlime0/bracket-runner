# Bracket Runner

Create, populate and run a single-elimination tournament.

- **Backend:** Java with `com.sun.net.httpserver` only (no libraries outside the JDK)
- **Frontend:** vanilla HTML and JavaScript, with Tailwind loaded from a CDN
- **Tests:** JUnit; the build fails unless the backend has 100% instruction, branch and line coverage of code reachable from valid input

## Run

Requires JDK 21 or newer. 
I tried to set it up so that nothing needs to be installed on machine other than JDK 21.

```sh
./mvnw verify                          # compile, test, enforce coverage (Windows: mvnw.cmd verify)
java -cp target/classes bracket.Server # then open http://localhost:8080
java -cp target/classes bracket.Server 9000   # another port
```

The coverage report is written to `target/site/jacoco/index.html`.

## Usage

1. Enter a size: a power of 2 between 2 and 64. It is checked as you type, and checked again by the server.
2. Enter names, one per line: between size/2 + 1 and size names. Empty first-round slots become byes, and those entrants advance automatically.
3. Click a name in a match to mark that entrant as the winner. You can change the entrants until the first winner is chosen.
4. Click **Reset** to start over.

## Layout

| File | Purpose |
|---|---|
| `src/main/java/bracket/Entrant.java` | ADT: one participant (name, unique id, eliminated flag) |
| `src/main/java/bracket/Bracket.java` | ADT: the tournament tree, stored as a heap-style array |
| `src/main/java/bracket/BracketController.java` | Request logic: route, then return a status and JSON |
| `src/main/java/bracket/Server.java` | HTTP wiring and static file serving |
| `src/main/resources/public/` | `index.html` and `app.js` |

## API

| Method | Path | Params | Success | Errors |
|---|---|---|---|---|
| GET | `/bracket` | none | 200 bracket | 404 if no bracket exists |
| POST | `/bracket/create` | `size` | 200 empty bracket | 400: missing / not a whole number / out of range / not a power of 2 / bracket already exists |
| POST | `/bracket/populate` | `names` (newline-separated) | 200 bracket, byes advanced | 400: no bracket / wrong count / already started |
| POST | `/bracket/winner` | `participantId` | 200 updated bracket | 400: no bracket / bad or unknown id / no opponent yet / eliminated / already champion |
| POST | `/bracket/reset` | none | 200 | none |

Parameters are sent form-encoded, in the body or the query string. Errors have the form `{"error": "message"}`.

Bracket JSON:

```json
{"size":4,"populated":true,"started":false,"champion":null,
 "rounds":[[{"a":{"id":0,"name":"A","eliminated":false},"b":null,"winner":0}, ...], ...]}
```

`rounds[r][k]` is match k of round r. `winner` is the id of the entrant who advanced, or null if the match is undecided.

## Changes from the project proposal

### Bracket rules

- **Entrant count.** The proposal's ADT description said `populate` fails if there are fewer than 1 or more than `size` participants. A bracket now needs between `size/2 + 1` and `size` entrants. This matches the proposal's API table ("400 if entrants <= size/2"), and it guarantees that no first-round match has two empty slots.
- **Byes (new).** Entrants `0 .. size/2 - 1` take the first slot of each first-round match, and the rest fill the second slots in order. An entrant with no first-round opponent advances to round 2 automatically when the bracket is populated. Byes do not count as the bracket having started.
- **Size limits.** The proposal allowed any power of 2. Size is now limited to 2 through 64: 1 would make a bracket with no matches, and larger brackets don't fit on screen.
- **Name parsing.** Lines can end in `\n`, `\r\n` or `\r`. Each name is trimmed and blank lines are skipped. Duplicate names are allowed, because each entrant gets its own unique id.
- **Re-populating.** The entrant list can be replaced until the first winner is chosen. After that, `populate` returns 400.

### Bracket ADT

- **Representation.** The tree is stored as a heap-style array: index 0 is the root (the champion), and the children of `i` are `2i+1` and `2i+2`. The proposal said "no node should have more than 2 children"; in the actual representation every internal node has exactly 2.
- **Operations.**
  - `create(int size)`, `populate(String names)` and `setWinner(int participantId)` are as proposed.
  - `getBracket()` is now `toJson()`.
  - New observers: `getSize`, `getRounds`, `isPopulated`, `isStarted`, `getEntrants`, `getSlot(round, index)` and `getChampion`. They let the tests check the bracket's state directly.
- **setWinner failures.** The proposal's failure cases are now specific errors:
  - an unknown id
  - an entrant who has been eliminated (covers "already decided")
  - an entrant who has no opponent yet
  - an entrant who is already the champion
- **Documentation.** The abstraction function and rep invariant are documented in the code. `Bracket.checkRep` checks the invariant at runtime, but only with `-DslowChecks=true`, which the tests use. Precondition checks always run if they are cheap, meaning they do not raise the average big-O time or space complexity of the function; any others belong behind `slowChecks`. `checkRep` and the precondition checks that need branches are excluded from coverage, because their failure branches cannot be reached from valid input.

### Entrant ADT

- Added `getId()` and `toJson()`.
- The constructor rejects a negative id and a null or blank name.
- Calling `eliminate()` on an entrant who is already eliminated has no effect.

### HTTP interface

- **`POST /bracket/reset` (new).** Removes the current bracket. Under the proposal, `create` fails once a bracket exists, which would have left no way to start over.
- **More 400 cases.**
  - `populate` also fails when `names` is missing or the bracket has already started.
  - `winner` also fails when `participantId` is missing or not a whole number, when no bracket exists, or when the entrant is eliminated or already the champion.
- **Formats.** The response format is specified (see Bracket JSON above). Errors are JSON in the form `{"error": "message"}`. Parameters are sent form-encoded.

### Architecture and frontend

- **BracketController (new).** All request handling lives in this plain Java class, so the tests can call it directly without HTTP. `Server` only connects it to `HttpServer`.
- **Static files.** `Server` also serves the frontend, so the page and the API share an origin and no CORS setup is needed.
- **Frontend.** The page has three steps: create, populate, then run. You click an entrant's name to mark them as the winner. Losers are crossed out, byes are labeled, and the champion is shown at the end. The names box shows a live count against the allowed range.

## AI Usage
- vscode copilot autocomplete (used throughout)
- Claude code 
  - Heavily used on javascript code
  - Used to write ~half of documentation (still reviewed by hand)
  - Used to write tests (branch and statement coverage checked by JaCoCo and loop coverage reviewed by myself)
