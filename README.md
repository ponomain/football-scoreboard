# Live Football World Cup Scoreboard

A small Java library that keeps a scoreboard of football matches played at
the same time. It can start a match, update its score, finish it and list
the matches in progress, ordered by total score (highest first) and, for
equal totals, by start (most recently started first).

Simple here means a small API and no infrastructure: no database, no
framework, no runtime dependencies. Storage sits behind an interface, so a
service can plug in a database later without touching the scoreboard rules.
The full design, with the alternatives considered, is in
[docs/design.md](docs/design.md).

## Usage

Requires Java 25. Everything is in the package `io.github.ponomain.scoreboard`.

```java
ScoreBoard board = new ScoreBoard();                    // in-memory storage

Match mexico = board.startMatch("Mexico", "Canada");    // LIVE, 0 - 0
board.updateScore(mexico.id(), 0, 5);                   // returns the new Match

Match spain = board.startMatch("Spain", "Brazil");
board.updateScore(spain.id(), 10, 2);

for (Match match : board.getSummary()) {                // live matches only
    System.out.println(match);                          // Spain 10 - Brazil 2
}                                                       // Mexico 0 - Canada 5

board.finishMatch(mexico.id());                         // leaves the summary

List<Match> history = board.findMatchesByTeam("mexico"); // [Mexico 0 - Canada 5], FINISHED
```

| Method | Returns | Fails with |
|---|---|---|
| `startMatch(String home, String away)` | the new `Match`, LIVE, 0 - 0 | `NullPointerException` for a `null` name; `IllegalArgumentException` for a blank name or the same team on both sides; `TeamAlreadyPlayingException` if a team is in a live match |
| `updateScore(UUID id, int home, int away)` | the updated `Match` | `NullPointerException` for a `null` id; `IllegalArgumentException` for a negative score; `MatchNotFoundException`; `MatchNotLiveException` if the match is finished |
| `finishMatch(UUID id)` | the finished `Match` | `NullPointerException` for a `null` id; `MatchNotFoundException`; `MatchNotLiveException` if it is already finished |
| `getSummary()` | an unmodifiable `List<Match>` of live matches, ordered | nothing; an empty list when no match is live |
| `findMatchesByTeam(String team)` | an unmodifiable `List<Match>` with every match of the team, live and finished, newest first | `NullPointerException` for a `null` name; `IllegalArgumentException` for a blank name; an empty list for an unknown team |

`Match` is an immutable record: `id` (`UUID`), `homeTeam`, `awayTeam`,
`homeScore`, `awayScore`, `status` (`LIVE` or `FINISHED`) and `startSequence`.
Every mutating call returns the resulting snapshot, so no second read is
needed. `MatchNotFoundException`, `MatchNotLiveException` and
`TeamAlreadyPlayingException` are unchecked and extend
`ScoreBoardException`, so a service can map them all to client errors in
one place.

## Extra operation: team match history

`findMatchesByTeam(team)` returns every match a team played or is playing,
home or away, `LIVE` and `FINISHED`, newest first. The name is matched like
every other team name (trimmed, case-insensitive), so `" MEXICO "` finds
`"Mexico"`. A team with no matches gives an empty list, not an error. The
list is an unmodifiable snapshot.

It was chosen because the other operations take a match id, while a client
usually knows only a team name. One query answers both "is this team playing
now, and in which match?" and "what has this team played?", and it uses the
decision to keep finished matches. The in-memory repository scans all matches
for it (O(n)), which is fine for the size of a tournament; a database would
index the team key.

## Build and test

```bash
./mvnw verify
```

```powershell
.\mvnw.cmd verify
```

JDK 25 is required (`maven.compiler.release` is 25). The only dependencies
are JUnit Jupiter 6 and AssertJ, in test scope. If the `java` on the `PATH` is not
JDK 25, point `JAVA_HOME` at a JDK 25 for the current shell only:

```bash
JAVA_HOME="/path/to/jdk-25" ./mvnw verify
```

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-25"
.\mvnw.cmd verify
```

The tests cover every rule in the table below, the example scenario from the
task, the ordering tie-break without any timing, the in-memory repository on
its own, and concurrent use of one board from many threads.

## Assumptions

The task leaves several points open. These are the choices made, and each
one is covered by a test.

| Case | Behaviour |
|---|---|
| `null` argument | `NullPointerException` |
| Blank team name (empty or whitespace only) | `IllegalArgumentException` |
| Team names | Surrounding white space is trimmed: `Character.isWhitespace` plus the no-break spaces U+00A0, U+2007 and U+202F. Inner spaces are kept. Characters are composed to Unicode NFC, so `"Curaçao"` typed with a combining cedilla is the same name. The trimmed name is what `Match` shows. Names are compared by a key: the trimmed name lower-cased with `Locale.ROOT` (NFC), so `"Spain"` and `" spain "` are the same team |
| Same team on both sides | `IllegalArgumentException` |
| A team already in a live match | `TeamAlreadyPlayingException`; no match is created. A team can play in only one live match at a time |
| A team whose earlier match is finished | May start a new match |
| Negative score | `IllegalArgumentException` |
| Score lower than the current one | Accepted (for example a VAR correction). Scores are absolute, not increments |
| The same score sent twice | Accepted, with the same result when sent twice in a row (not a guard against another client changing the match in between) |
| Unknown match id | `MatchNotFoundException` |
| Update or finish of a finished match | `MatchNotLiveException` |
| Finishing a match | The match is not deleted. It keeps its score and gets the status `FINISHED`, so finished matches stay stored |
| No live matches | `getSummary()` returns an empty list |
| History of a team with no matches | `findMatchesByTeam` returns an empty list |

Invalid calls are never ignored silently: they fail with an exception.

## Reasoning and approaches

Three shapes were considered (details in [docs/design.md](docs/design.md)):

- **A single class** with a map and synchronized methods: least code, but the
  storage is hard-wired, so adding a database means rewriting the class.
  Rejected, because it works against the goal of embedding the library in a
  service.
- **Rules in `ScoreBoard`, storage behind `MatchRepository`**, immutable
  `Match` snapshots and a read-write lock in `ScoreBoard`. This was chosen:
  small API, pluggable storage, visible thread safety.
- **Rules split into the repository**, each repository guaranteeing atomicity
  and no lock in `ScoreBoard`. Closer to how a database works, but the rule
  "this team is not already playing" spans several records and is hard to
  express atomically in a generic interface. Rejected as complexity without a
  current need.

Decisions that follow from the chosen shape:

- **Ordering does not use the clock.** Each match gets a `startSequence` from
  the repository that grows with every started match. The summary sorts by
  total score descending, then by `startSequence` descending. The sequence is
  unique, so the order is total and cannot tie or flake. A database
  implementation can back it with a database sequence.
- **Immutable matches.** `Match` is a record with no setters. An update does
  not edit the stored object: `updateScore` builds a new `Match` with the new
  score and saves it in place of the old one. The `Match` a caller receives is
  therefore only a snapshot. Changing it is impossible, and changing the
  scoreboard state is possible only through `updateScore` and `finishMatch`,
  where the checks live (no negative score, no update of a finished match, the
  lock). It also means `getSummary()` hands out matches that no other thread
  can change while they are being read.
- **Ids are UUIDs**, generated on start, so they stay unique if several service
  instances write to one shared database.
- **Rules live in `ScoreBoard`, not in the repository.** Validation, "team
  already playing", status changes and ordering behave the same for every
  storage. `MatchRepository` has five methods: `nextStartSequence()`,
  `save(Match)`, `findById(UUID)`, `findLive()` and `findByTeam(String teamKey)`.
  `InMemoryMatchRepository`, the default, is a `ConcurrentHashMap` and an
  `AtomicLong`.
- **Team-name matching is part of the storage contract.** `TeamNames.key(String)`
  is public, so a repository can store and index the same key the scoreboard
  compares by.
- **Thread safety.** `ScoreBoard` is safe for use by many threads in one
  process. Writes take the write lock, so "no live match for this team, then
  save" cannot interleave; `getSummary()` takes the read lock and works on
  immutable snapshots. Use one `ScoreBoard` per repository instance: the lock
  lives in the board, so two boards over the same repository are not protected
  against each other.

## Trade-offs and known limits

- **Linear scans.** `getSummary()` and the "team already playing" check read
  all live matches: O(n) per call, plus a sort for the summary. A World Cup
  has 64 matches, and a production deployment would query a database with
  indexes. An in-memory index would add complexity without a measurable gain.
- **The lock covers one process.** With a shared database and several service
  instances, the "team already playing" rule and concurrent updates need
  database constraints or optimistic locking.
- **No version on `Match`.** Optimistic locking across instances needs one,
  passed back to the repository on `save`. A version column kept only inside
  the repository cannot catch an update based on a stale read, because
  `ScoreBoard` reads and saves in separate calls.
- **Storage failures are not modelled.** `MatchRepository` declares no checked
  exceptions, so a database implementation has to wrap its own errors (lost
  connection, timeout) in an unchecked exception. `ScoreBoard` does not catch
  or retry them; they reach the caller.
- **No ready-made database or framework integration.** A service writes a
  small adapter (next section). Separate JPA or Spring Boot modules are
  possible next steps, outside this library.
- **The in-memory repository grows with history**, because matches are never
  removed.
- **No timestamps.** The order of starts is known, the time is not.

## Using a database

The library ships no database code. A service that wants persistent storage
implements `MatchRepository` and passes it to `new ScoreBoard(repository)`; the
rules, ordering and locking stay in `ScoreBoard`. `Match` is the immutable
domain model and the public result type, and the library has no DTO layer: the
service maps `Match` to and from its own entity.

One rule matters: every repository call is its own committed transaction, and
calls to `ScoreBoard` must not be wrapped in an outer transaction. The lock is
released when a `ScoreBoard` method returns, but an outer transaction would
commit later, so another thread could miss the new match and start a second
live match for the same team. With several service instances the lock does not
span processes, so the database must enforce the rule itself.

The table layout, the adapter outline and the multi-instance limits are in
[docs/design.md](docs/design.md), section 5.9.
