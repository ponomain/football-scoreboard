# Live Football World Cup Scoreboard

A small Java library that keeps a scoreboard of football matches played at
the same time: start a match, update its score, finish it and list the
matches in progress. The list is ordered by total score (highest first)
and, for equal totals, by start (most recently started first).

It has no database, framework or runtime dependencies. Storage sits behind
an interface, so a service can plug in a database later without touching the
scoreboard rules. The design and the alternatives considered are in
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

`Match` is an immutable record: `id` (`UUID`), `homeTeam`, `awayTeam`,
`homeScore`, `awayScore`, `status` (`LIVE` or `FINISHED`) and
`startSequence`. Every call that changes a match returns the new snapshot,
and the returned lists are unmodifiable.

## Extra operation: team match history

`findMatchesByTeam(team)` returns every match a team played or is playing,
home or away, `LIVE` and `FINISHED`, newest first.

It was chosen because the other operations take a match id, while a client
usually knows only a team name. One query answers both "is this team playing
now, and in which match?" and "what has this team played?", and it uses the
decision to keep finished matches.

## Build and test

```bash
./mvnw verify
```

```powershell
.\mvnw.cmd verify
```

The build needs JDK 25. The only dependencies are JUnit Jupiter 6 and
AssertJ, in test scope. If `JAVA_HOME` does not point at JDK 25, set it for
the current shell, using the path of your own JDK:

```bash
export JAVA_HOME="/path/to/jdk-25"
```

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-25"
```

## Assumptions

The task leaves several points open. Each choice below is covered by a test.
Invalid calls are never ignored silently.

| Case | Behaviour |
|---|---|
| `null` argument | `NullPointerException` |
| Blank team name (empty or whitespace only) | `IllegalArgumentException` |
| Team names | Surrounding white space is trimmed, including the no-break spaces U+00A0, U+2007 and U+202F; inner spaces are kept. Names are composed to Unicode NFC. `Match` shows the trimmed name |
| Comparing names | Case-insensitive (lower-cased with `Locale.ROOT`), so `"Spain"` and `" spain "` are the same team |
| Same team on both sides | `IllegalArgumentException` |
| A team already in a live match | `TeamAlreadyPlayingException`; no match is created |
| A team whose earlier match is finished | May start a new match |
| Negative score | `IllegalArgumentException` |
| Score lower than the current one | Accepted (for example a VAR correction). Scores are absolute, not increments |
| The same score sent twice | Accepted. This does not guard against another client changing the match in between |
| Unknown match id | `MatchNotFoundException` |
| Update or finish of a finished match | `MatchNotLiveException` |
| Finishing a match | It keeps its score, gets the status `FINISHED` and stays stored |
| No live matches, or a team with no matches | An empty list |

The three scoreboard exceptions are unchecked and extend
`ScoreBoardException`, so a service can map them to client errors in one
place.

## Reasoning

Three shapes were considered:

- A single class with a map and synchronized methods. Least code, but the
  storage is hard-wired, so adding a database means rewriting the class.
- Rules in `ScoreBoard`, storage behind `MatchRepository`, immutable `Match`
  snapshots and a read-write lock. **Chosen**: small API, pluggable storage,
  visible thread safety.
- Atomicity guaranteed by each repository, with no lock in `ScoreBoard`. The
  rule "this team is not already playing" spans several records and is hard
  to express atomically in a generic interface.

Decisions that follow from the chosen shape:

- **Ordering does not use the clock.** The repository gives each match a
  unique, growing `startSequence`, so the order cannot tie or flake.
- **Matches are immutable.** `updateScore` saves a new `Match` in place of the
  old one, so state changes only through `updateScore` and `finishMatch`,
  where the checks live.
- **Ids are UUIDs**, so they stay unique if several service instances write to
  one database.
- **Rules live in `ScoreBoard`**, so they behave the same for every storage.
  `TeamNames.key(String)` is public, so a repository can index the same key
  the scoreboard compares by. `InMemoryMatchRepository` is the default.
- **Thread safety.** Writes take the write lock and reads the read lock. Use
  one `ScoreBoard` per repository instance, because the lock lives in the
  board.

## Trade-offs and known limits

- **Linear scans.** `getSummary()`, the history query and the "already
  playing" check are O(n). A World Cup has 64 matches, and a database would
  use indexes.
- **The lock covers one process.** With a shared database and several service
  instances, the database has to enforce "one live match per team", and
  concurrent updates need constraints or optimistic locking.
- **No version on `Match`.** Optimistic locking across instances needs one,
  passed back on `save`; a version kept only inside the repository cannot
  catch an update based on a stale read.
- **Storage failures are not modelled.** A database repository has to wrap its
  errors in unchecked exceptions; `ScoreBoard` does not catch or retry them.
- **The in-memory repository grows with history**, because matches are never
  removed.
- **No timestamps.** The order of starts is known, the time is not.

## Using a database

The library ships no database, JPA or Spring code. A service implements
`MatchRepository`, maps `Match` to and from its own entity and passes the
repository to `new ScoreBoard(repository)`.

Every repository call must be its own committed transaction: do not wrap
calls to `ScoreBoard` in an outer transaction. The lock is released when a
method returns, so before an outer commit another thread could start a second
live match for the same team.

The table layout and the adapter outline are in
[docs/design.md](docs/design.md), section 5.9.
