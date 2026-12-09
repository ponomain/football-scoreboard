# Live Football World Cup Scoreboard - Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A thread-safe Java 25 library that keeps a live football scoreboard with match history, built test-first.

**Architecture:** `ScoreBoard` owns the rules (validation, statuses, ordering) and a read-write lock. Storage sits behind `MatchRepository`, with an in-memory default. `Match` is an immutable record; every change saves a new value.

**Tech Stack:** Java 25, Maven (with Maven Wrapper), JUnit Jupiter, AssertJ.

**Requirements:** `docs/task.md` (the task statement)

**Spec:** `docs/design.md`

**Order of authority:** `docs/task.md` > `docs/design.md` > this plan.
Nothing may contradict the task statement. If a lower document disagrees
with a higher one, stop and raise it with the owner before going on.

## Global Constraints

- Java release 25. Maven project, packaged as a plain jar.
- No runtime dependencies. Test scope only: JUnit Jupiter (via `junit-bom`) and AssertJ, latest stable versions at build time.
- Coordinates: groupId `io.github.ponomain`, artifactId `football-scoreboard`, version `1.0.0-SNAPSHOT`. All code in package `io.github.ponomain.scoreboard`.
- All code comments, Javadoc, README, AI.md and commit messages in English.
- Commits are authored by the repository owner only: no `Co-Authored-By` trailer. Every commit and every push needs the owner's explicit approval.
- Every commit builds and passes `./mvnw verify`.
- The extra operation (Task 8) is its own commit.
- `docs/ai-log.md` is git-ignored and never committed.

## Review Focus

Inputs the spec implies that are most likely to bite a user, each pinned by a test in the owning task:

1. The same team spelled differently ("Spain" vs " spain ") is already playing → `TeamAlreadyPlayingException` (Task 4).
2. A team live as the *away* side tries to start as the *home* side of a new match → rejected (Task 4).
3. The default locale is Turkish (`tr-TR`): "ITALY" and "italy" must still match (Task 2).
4. Scores near `Integer.MAX_VALUE`: `totalScore()` does not overflow and ordering stays correct (Task 5).
5. A caller modifies a returned list → `UnsupportedOperationException`, board unchanged (Task 4).

## Workflow

Every task goes through the same chain:

1. The task owner (named in the task) implements it, tests first.
2. `java-code-reviewer` reviews the task's diff (read-only) against this plan and `docs/design.md`. Findings go back to the owner until none is left that matters.
3. `git-repo-maintainer` proposes the commit: files, message, commands.
4. The repository owner approves, and the commit is made.

```mermaid
flowchart TD
  Me([Owner]) -->|requirements, decisions| C[Coordinator]
  C --> D[docs/design.md] --> DR[Design review agent] -->|questions| C
  C --> P[docs/plan.md]
  P --> B[java-build-engineer: Maven build]
  B --> CR[java-code-reviewer: task review]
  CR -->|findings| B
  CR --> G[git-repo-maintainer: commit proposal]
  G --> A{Owner approval}
  A -->|next core task| E[java-engineer: tests first, then code]
  E --> CR
  CR -->|findings| E
  A -->|core done| QA[java-qa-engineer: concurrency and edge-case tests]
  QA --> CR
  A -->|docs| GD[git-repo-maintainer: README, AI.md]
  GD --> CR
  A -->|all tasks done| F[java-code-reviewer: whole-branch review<br/>git-repo-maintainer: fresh-clone build]
```

---

### Task 1: Maven build

Owner: `java-build-engineer`.

**Files:**
- Create: `pom.xml`, `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties`

**Interfaces:**
- Produces: `./mvnw verify` as the build and test command for all later tasks.

- [ ] **Step 1: Check the JDK.** Run `java -version`. Expected: version 25 or later. If not, stop and report to the owner.
- [ ] **Step 2: Write `pom.xml`** with the coordinates from Global Constraints, `maven.compiler.release` 25, UTF-8 encoding, `junit-bom` import, `junit-jupiter` and `assertj-core` in test scope, and pinned versions of `maven-compiler-plugin` and `maven-surefire-plugin` (3.x). Compiler flags `-Xlint:all` and `-Werror`.
- [ ] **Step 3: Add the Maven Wrapper** (`mvn wrapper:wrapper`, latest stable Maven 3.9.x). Check that `mvnw` has git mode `100755` once staged.
- [ ] **Step 4: Verify.** Run `./mvnw -q verify`. Expected: exit code 0 (no sources yet).
- [ ] **Step 5: Commit** (after owner approval): `Add Maven build with JUnit and AssertJ`.

### Task 2: Domain model

Owner: `java-engineer`. TDD.

**Files:**
- Create: `src/main/java/io/github/ponomain/scoreboard/{MatchStatus,Match,TeamNames}.java`
- Create: `src/main/java/io/github/ponomain/scoreboard/{ScoreBoardException,MatchNotFoundException,MatchNotLiveException,TeamAlreadyPlayingException}.java`
- Test: `src/test/java/io/github/ponomain/scoreboard/{MatchTest,TeamNamesTest}.java`

**Interfaces:**
- Produces:
  - `enum MatchStatus { LIVE, FINISHED }`.
  - `record Match(UUID id, String homeTeam, String awayTeam, int homeScore, int awayScore, MatchStatus status, long startSequence)`, with `long totalScore()`, `boolean isLive()`, `Match withScore(int homeScore, int awayScore)`, `Match finish()`, `boolean involves(String teamKey)`, and `toString()` returning `"Mexico 0 - Canada 5"`.
  - `final class TeamNames`: `static String displayName(String name)` (trimmed) and `static String key(String name)` (trimmed, `toLowerCase(Locale.ROOT)`). Both throw `NullPointerException` for `null` and `IllegalArgumentException` for a blank name.
  - `class ScoreBoardException extends RuntimeException`, and its subclasses `MatchNotFoundException(UUID id)`, `MatchNotLiveException(Match match)` and `TeamAlreadyPlayingException(String team, Match liveMatch)`. Messages name the match or team.

- [ ] **Step 1: Write failing tests**
  - `TeamNamesTest`: `key(" Spain ")` is `"spain"`; `displayName(" Spain ")` is `"Spain"`; `key("")` and `key("   ")` throw `IllegalArgumentException`; `key(null)` throws `NullPointerException`; with `Locale.setDefault(Locale.forLanguageTag("tr-TR"))` (restored in `@AfterEach`), `key("ITALY")` equals `key("italy")`.
  - `MatchTest`: `totalScore()` of 0-5 is 5; `totalScore()` of `Integer.MAX_VALUE`-`Integer.MAX_VALUE` is `4294967294L`; a negative score in the constructor throws `IllegalArgumentException`; a `null` id, team or status throws `NullPointerException`; `withScore(1, 2)` returns a new match with the same id, teams, status and sequence; `finish()` gives status `FINISHED`; `involves("canada")` is true for Mexico - Canada and `involves("brazil")` is false; `toString()` is `"Mexico 0 - Canada 5"`.
- [ ] **Step 2: Run** `./mvnw -q test`. Expected: compilation failure (types missing).
- [ ] **Step 3: Implement the types** above. `Match` validates in its compact constructor.
- [ ] **Step 4: Run** `./mvnw -q verify`. Expected: all tests pass.
- [ ] **Step 5: Commit** (after owner approval): `Add match domain model`.

### Task 3: Match repository

Owner: `java-engineer`. TDD.

**Files:**
- Create: `src/main/java/io/github/ponomain/scoreboard/{MatchRepository,InMemoryMatchRepository}.java`
- Test: `src/test/java/io/github/ponomain/scoreboard/InMemoryMatchRepositoryTest.java`

**Interfaces:**
- Consumes: `Match` (Task 2).
- Produces: `interface MatchRepository { long nextStartSequence(); void save(Match match); Optional<Match> findById(UUID id); List<Match> findLive(); }`. Javadoc states that a repository is used by one `ScoreBoard`. `final class InMemoryMatchRepository implements MatchRepository` uses a `ConcurrentHashMap<UUID, Match>` and an `AtomicLong`.

- [ ] **Step 1: Write failing tests:** `nextStartSequence()` returns 1, 2, 3 on successive calls; `save` then `findById` returns the match; saving a match with the same id replaces it; `findById` of an unknown id is empty; `findLive()` returns only `LIVE` matches; `save(null)` throws `NullPointerException`.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest=InMemoryMatchRepositoryTest`. Expected: compilation failure.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./mvnw -q verify`. Expected: pass.
- [ ] **Step 5: Commit** (after owner approval): `Add match repository with in-memory implementation`.

### Task 4: Start a match and get the summary

Owner: `java-engineer`. TDD.

**Files:**
- Create: `src/main/java/io/github/ponomain/scoreboard/ScoreBoard.java`
- Test: `src/test/java/io/github/ponomain/scoreboard/ScoreBoardTest.java` (one `@Nested` class per operation)

**Interfaces:**
- Consumes: Tasks 2 and 3.
- Produces: `final class ScoreBoard` with `ScoreBoard()` (in-memory repository), `ScoreBoard(MatchRepository repository)`, `Match startMatch(String homeTeam, String awayTeam)` and `List<Match> getSummary()`. It holds a `ReentrantReadWriteLock`: writes take the write lock, reads the read lock.

- [ ] **Step 1: Write failing tests** (`@Nested class StartMatch`, `@Nested class Summary`):
  - A new match is `LIVE`, 0-0, with trimmed display names and a non-null id.
  - Blank or `null` names, and the same team on both sides (`"Spain"`, `" spain "`), are rejected (`IllegalArgumentException` / `NullPointerException`).
  - Starting `"spain"` vs `"Italy"` while `"Spain"` - `"Brazil"` is live throws `TeamAlreadyPlayingException` (Review Focus 1).
  - Starting `"Brazil"` vs `"Chile"` while `"Spain"` - `"Brazil"` is live throws `TeamAlreadyPlayingException` (Review Focus 2).
  - A rejected start saves nothing: the summary is unchanged.
  - With all matches at 0-0, the summary lists the most recently started match first.
  - The summary of an empty board is empty.
  - `getSummary().add(...)` and `.clear()` throw `UnsupportedOperationException`, and a fresh `getSummary()` is unchanged (Review Focus 5).
- [ ] **Step 2: Run** `./mvnw -q test -Dtest=ScoreBoardTest`. Expected: compilation failure.
- [ ] **Step 3: Implement.** Sort with `Comparator.comparingLong(Match::totalScore).reversed().thenComparing(Comparator.comparingLong(Match::startSequence).reversed())`, then return `List.copyOf(...)`.
- [ ] **Step 4: Run** `./mvnw -q verify`. Expected: pass.
- [ ] **Step 5: Commit** (after owner approval): `Add scoreboard with match start and live summary`.

### Task 5: Update the score

Owner: `java-engineer`. TDD.

**Files:**
- Modify: `ScoreBoard.java`
- Test: `ScoreBoardTest.java` (`@Nested class UpdateScore`); create `src/test/java/io/github/ponomain/scoreboard/ExampleScenarioTest.java`

**Interfaces:**
- Produces: `Match updateScore(UUID id, int homeScore, int awayScore)`, which returns the updated snapshot.

- [ ] **Step 1: Write failing tests:**
  - An update sets absolute scores; a lower score is accepted (0-1, then 0-0); the same score sent twice gives the same result.
  - A negative score throws `IllegalArgumentException`; a `null` id throws `NullPointerException`; an unknown id throws `MatchNotFoundException`.
  - Scores near the `int` limit: a match at `Integer.MAX_VALUE`-`Integer.MAX_VALUE` is listed before a match at 10-10 (Review Focus 4).
  - `ExampleScenarioTest`: the five matches and scores from design section 5.4 give exactly the summary order in 5.4. Assert with `extracting(Match::toString).containsExactly("Uruguay 6 - Italy 6", "Spain 10 - Brazil 2", "Mexico 0 - Canada 5", "Argentina 3 - Australia 1", "Germany 2 - France 2")`.
- [ ] **Step 2: Run** `./mvnw -q test`. Expected: compilation failure.
- [ ] **Step 3: Implement** under the write lock: find, check live (`MatchNotLiveException` comes in Task 6, but implement the check now), `withScore`, save.
- [ ] **Step 4: Run** `./mvnw -q verify`. Expected: pass.
- [ ] **Step 5: Commit** (after owner approval): `Add score updates and the example scenario test`.

### Task 6: Finish a match

Owner: `java-engineer`. TDD.

**Files:**
- Modify: `ScoreBoard.java`
- Test: `ScoreBoardTest.java` (`@Nested class FinishMatch`)

**Interfaces:**
- Produces: `Match finishMatch(UUID id)`, which returns the `FINISHED` snapshot.

- [ ] **Step 1: Write failing tests:** a finished match leaves the summary; finishing it again throws `MatchNotLiveException`; updating a finished match throws `MatchNotLiveException`; finishing an unknown id throws `MatchNotFoundException`; after finishing Spain - Brazil, `startMatch("Spain", "Italy")` succeeds; the finished match is still in the repository with status `FINISHED`.
- [ ] **Step 2: Run** `./mvnw -q test -Dtest=ScoreBoardTest`. Expected: the new tests fail.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** `./mvnw -q verify`. Expected: pass.
- [ ] **Step 5: Commit** (after owner approval): `Add finishing matches with status history`.

### Task 7: Concurrency and edge-case hardening

Owner: `java-qa-engineer` writes the tests (test sources only); `java-engineer` fixes any production bug they reveal.

**Files:**
- Test: `src/test/java/io/github/ponomain/scoreboard/ScoreBoardConcurrencyTest.java`
- Modify (tests only): existing test classes, for any edge case Tasks 2-6 missed

- [ ] **Step 0: Edge-case hunt.** Read `docs/design.md` section 5.3 and the tests of Tasks 2-6. Add a test for every rule in 5.3 that has none, and for any input that breaks a rule (for example names with tabs or non-breaking spaces, or an update right after a rejected start). Report each bug found to `java-engineer`, with the failing test.

- [ ] **Step 1: Write tests.** Threads start together on a `CountDownLatch` gate in an `ExecutorService`; no sleeps and no timing thresholds.
  - 32 threads each call `startMatch("Spain", "Team" + i)` at once: exactly one succeeds, 31 throw `TeamAlreadyPlayingException`, and the summary has one match.
  - 16 threads each own one match and apply 1 000 increasing updates: afterwards every match has its last score, and the summary has 16 matches in valid order.
  - Readers call `getSummary()` while writers update: every summary returned is sorted and contains only `LIVE` matches.
- [ ] **Step 2: Run** `./mvnw -q verify` 5 times. Expected: pass every time.
- [ ] **Step 3: Commit** (after owner approval): `Add concurrency tests for the scoreboard`.

### Task 8: Extra operation - team match history (distinct commit)

Owner: `java-engineer`. TDD. The README section is written by `git-repo-maintainer` in the same commit.

**Files:**
- Modify: `MatchRepository.java`, `InMemoryMatchRepository.java`, `ScoreBoard.java`, `README.md`
- Test: `InMemoryMatchRepositoryTest.java`; `src/test/java/io/github/ponomain/scoreboard/TeamHistoryTest.java`

**Interfaces:**
- Produces: `List<Match> MatchRepository.findByTeam(String teamKey)` and `List<Match> ScoreBoard.findMatchesByTeam(String team)` (read lock, newest first by `startSequence`, unmodifiable).

- [ ] **Step 1: Write failing tests:** the history includes home and away matches, `LIVE` and `FINISHED`, newest first; `" MEXICO "` finds `"Mexico"`; an unknown team gives an empty list; a blank name throws `IllegalArgumentException`; a team that played twice (after finishing) has two entries; the returned list is unmodifiable.
- [ ] **Step 2: Run** `./mvnw -q test`. Expected: compilation failure.
- [ ] **Step 3: Implement**, and add the README section: what the operation does and why it was chosen (design section 5.6).
- [ ] **Step 4: Run** `./mvnw -q verify`. Expected: pass.
- [ ] **Step 5: Commit** (after owner approval): `Add team match history`.

### Task 9: README

Owner: `git-repo-maintainer`. Done after Task 7 and before Task 8, so that Task 8 only adds its section.

**Files:**
- Create: `README.md`

- [ ] **Step 1: Write** the README sections: overview, usage example (design 5.1), build and test (`./mvnw verify`), assumptions (design 5.3), reasoning and approaches (design 4), trade-offs and known limits (design 5.8 and 7), and "Using a database" (design 5.9): the `matches` table, a Spring Data JPA / Hibernate adapter sketch with its own entity (one sentence: the library has no DTO layer, `Match` is the immutable domain model and public result type, and the adapter maps it to and from its entity), the rule that every repository call is its own transaction with no outer transaction around `ScoreBoard` calls, the multi-instance limits, and separate JPA or Spring Boot modules as a possible next step. Mark the adapter sketch as illustrative, not shipped and not compiled in this repository. Link `docs/design.md`.
- [ ] **Step 2: Verify** every code sample and claim against the code.
- [ ] **Step 3: Commit** (after owner approval): `Add README`.

### Task 10: AI.md and final checks

Owners: `git-repo-maintainer` (AI.md, fresh-clone check) and `java-code-reviewer` (review).

**Files:**
- Create: `AI.md`

- [ ] **Step 1: Write `AI.md`** from `docs/ai-log.md`. No local paths and no personal data. Sections:
  1. Summary: the tools and how AI was used, phase by phase.
  2. AI workflow: a table of every agent used, with its responsibility and its boundaries (what it may not do); a Mermaid diagram of the chain from requirements to commit (coordinator, design, design review, plan, per-task test-first implementation, per-task review, commit proposal, owner approval, final review, fresh-clone build); the control gates (owner approval for every commit and push, tests before code, a green build for every commit, automatic logging of prompts and replies as the source of the prompt history). Describe only what actually happened, as recorded in the log.
  3. Decisions: who proposed and who decided each key decision.
  4. Where the owner corrected or redirected the AI.
  5. How AI output was verified.
  6. Prompt history, grouped by phase, each prompt as a faithful professional English rendering with one line on its outcome; the tooling setup as one line.
  7. Artifacts that guided implementation: `docs/design.md`, `docs/plan.md`.
- [ ] **Step 2: Review** the whole branch with `java-code-reviewer`. Fix findings through `java-engineer`.
- [ ] **Step 3: Fresh-clone check:** clone into a temporary folder, run `./mvnw verify`. Expected: BUILD SUCCESS.
- [ ] **Step 4: Commit** (after owner approval): `Add AI usage notes`.

Order of execution: the design and this plan are committed first
(`Add design document and implementation plan`), then tasks 1, 2, 3, 4,
5, 6, 7, 9, 8, 10.
