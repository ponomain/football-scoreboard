# AI usage

This file describes how AI tools were used on the Live Football World Cup
Scoreboard exercise, as required by the coding exercise: a short
summary of the tools, the prompt history and other context, and the
artifacts that guided the implementation.

It is compiled from a local working log that was kept automatically while
the work was done (see "Gaps in the record" at the end). Nothing here is
reconstructed from memory: where the log has no record, this file says so.
The owner is the person who owns the repository and made every decision
that matters; "the coordinator" is the main AI assistant session.

## 1. Summary

**Tools.** Claude Code (desktop app), model Claude Sonnet 5.5 for the
coordinator, used as an orchestrating assistant, plus specialised Claude Code
subagents (each running on the model set in its agent definition) that the
coordinator dispatched, one task at a time:
`git-repo-maintainer`, `java-build-engineer`, `java-engineer`,
`java-qa-engineer` and `java-code-reviewer`.

**How AI was used, phase by phase.**

1. *Repository setup.* The owner attached the exercise text and asked for
   an empty repository, then for the global agent set to be used.
   `git-repo-maintainer` wrote `.gitignore`, `.gitattributes` and a local
   usage log, and proposed the first commit (`Set up repository hygiene`).
   The owner added the rules that govern everything below: every commit and every push needs the owner's
   approval.
2. *Design.* A brainstorming discussion between the owner and the
   coordinator produced `docs/design.md` (goals, non-goals, three
   approaches, rules and corner cases, storage, concurrency, known limits)
   and then `docs/plan.md` (ten tasks, each test-first, each ending in a
   commit). The owner approved the design, then asked for the exercise
   text to be kept in the repository as `docs/task.md` (removed later, see section 7) and fixed the order
   of authority: the exercise text, then the design, then the plan.
   Committed as `Add design document and implementation plan`,
   `Name the order of authority in the plan` and
   `Document storage limits in the design`.
3. *Build (Task 1).* `java-build-engineer` wrote the Maven build and the
   Maven Wrapper. The owner changed the target from Java 21 to Java 25.
   Commits: `Target Java 25`, `Add Maven build with Java 25 and JUnit 6`,
   `Add Maven Wrapper pinned to Maven 3.9.16`.
4. *Implementation (Tasks 2 to 6).* `java-engineer` implemented each task
   test-first; `java-code-reviewer` reviewed each diff read-only before
   any commit was proposed. Commits: `Use a plain UUID as the match id and
   document database use`, `Add TeamNames for team name normalisation`,
   `Add immutable Match record and MatchStatus`,
   `Add ScoreBoard exception hierarchy`,
   `Add match repository with in-memory implementation`,
   `Document that the library has no DTO layer`,
   `Add scoreboard with match start and live summary`,
   `Add score updates and the example scenario test`,
   `Shorten Javadoc in Match and MatchRepository`,
   `Simplify the prompt history item in the AI.md plan`,
   `Add finishing matches with status history`.
5. *Hardening (Task 7).* `java-qa-engineer` added concurrency tests and
   edge-case tests and found a real defect: no-break spaces were not
   trimmed from team names, so `"Spain"` and `"Spain<NBSP>"` were two
   teams. The owner decided to fix it; `java-engineer` fixed it test-first.
   Commits: `Add concurrency tests for the scoreboard`,
   `Trim no-break spaces in team names and cover whitespace edge cases`.
6. *README and extra operation (Tasks 9 and 8).* `git-repo-maintainer`
   wrote the README from the code and design; a reviewer checked every
   claim and found one misleading statement about optimistic locking, which
   was corrected (`Correct the optimistic locking and whitespace notes in
   the design`, `Add README`). The one extra operation chosen by the owner,
   a team's match history, landed in its own commit:
   `Add team match history`.
7. *Final (Task 10).* This file, a review of the whole branch, a build from
   a fresh clone and a scan of the tracked files.

## 2. AI workflow

### Agents

| Agent | Responsibility in this project | Boundaries (may not) |
|---|---|---|
| Coordinator (main session) | Talks to the owner; runs the design discussion; writes `docs/design.md` and `docs/plan.md` (and wrote `docs/task.md`, removed later); writes the brief for every agent; checks every agent report (runs the build, checks bytes); applied a few small review fixes itself; asks the owner for approval | Does not commit or push without the owner's explicit approval of that specific action; when it disagreed with the owner it advised, and the owner decided |
| `git-repo-maintainer` | Repository hygiene (`.gitignore`, `.gitattributes`); commit proposals with files, message and commands (Tasks 1 and 2); the README; this file; the fresh-clone check and the tracked-files scan | Owns commits and documentation, but only commits after the owner's explicit approval of each commit; no GitHub writes (push, PR) without approval; writes no production code, tests or build files |
| `java-build-engineer` | `pom.xml` and the Maven Wrapper (Task 1) | Build files only; no commits; may use only what Maven downloads itself, no JDK or Maven installers |
| `java-engineer` | Production code and its unit tests, test-first (Tasks 2 to 6 and 8, and the whitespace fix) | No build files; no commits or pushes; did not edit `docs/` |
| `java-qa-engineer` | Concurrency tests and edge-case tests (Task 7) | Test sources only; does not fix production bugs, it reports them to the owner |
| `java-code-reviewer` | Independent review of each task's diff against the exercise, the design and the plan; review of the README | Read-only: edits nothing, commits nothing; findings go back to the implementer |

Every commit and push in this repository was approved by the owner in the
conversation. In practice the commit commands were run by the main session
after that approval; `git-repo-maintainer` prepared the commit proposals
for Tasks 1 and 2 and wrote the README.

### Chain from requirements to commit

```mermaid
flowchart TD
  O([Owner]) -->|requirements, decisions| C[Coordinator]
  C --> D[docs/design.md]
  D --> OD{Owner reviews and approves the design}
  OD --> P[docs/plan.md]
  P --> T[Next task]
  T --> I[Implementer: build, engineer or QA agent]
  I --> R1[Tests first: red evidence]
  R1 --> R2[Code, then green ./mvnw verify]
  R2 --> RV[java-code-reviewer: read-only task review]
  RV -->|findings| FX[Fixes by implementer or coordinator]
  FX --> RV
  RV -->|no findings that matter| CP[Commit proposal: files, message, commands]
  CP --> OA{Owner approves this commit}
  OA -->|approved| CM[Commit]
  CM --> PA{Owner approves the push}
  PA -->|approved| PU[Push]
  PU --> T
  PU -->|all tasks done| FR[Whole-branch review]
  FR --> FC[Fresh-clone build and tracked-files scan]
```

Two points about what the log shows. First, the plan sketched a separate
design-review agent; the log records no such run, only the owner reading and
approving the design, so the diagram shows the owner at that step. Second,
the whole-branch review (Task 10, step 2) by `java-code-reviewer` ran after
the fresh-clone build and after this file was drafted. It covered the
library, the tests, `README.md`, `docs/design.md` and this file, and its
findings were applied before the final commits, apart from a few cosmetic
ones.

### Control gates

- **Owner approval for every commit and every push.** Approval of one
  commit was not treated as approval of the next. Agents were told in their
  briefs not to commit or push.
- **Small commits.** The owner asked for small commits and later relaxed it
  to a guideline of about 500 lines where code is logically inseparable
  (for example the generated Maven Wrapper scripts).
- **Tests before code, with red evidence.** Implementers had to show the
  failing run (compilation failure or red test) before the green run.
- **A green `./mvnw verify` before each commit**, with `-Xlint:all -Werror`
  so any compiler warning fails the build.
- **Independent review of each task** by a read-only reviewer before a
  commit was proposed.
- **Byte checks.** Changed source files were checked for carriage-return
  bytes and for non-ASCII bytes.
- **Prompts and replies logged automatically.** The owner's prompts and the
  assistant's final replies were appended to a local log by a hook, so the
  prompt history below comes from a record, not from memory.

## 3. Decisions

| Decision | Proposed by                                                                                                      | Decided by                                                               |
|---|------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------|
| Minimal but robust library: corner cases handled, extensible, easy to use, embeddable in a microservice with a database | Owner                                                                                                            | Owner                                                                    |
| Operations take the match id, not a pair of team names (avoids team-order mix-ups and typos) | Owner                                                                                                            | Owner                                                                    |
| Matches are never deleted; each has a status LIVE or FINISHED; history matters | Owner                                                                                                            | Owner                                                                    |
| Scores are absolute, can go down (VAR corrections), negative rejected | Coordinator                                                                                                      | Owner (accepted)                                                         |
| Structure "B": rules in `ScoreBoard`, storage behind a `MatchRepository` interface with an in-memory default, immutable `Match` snapshots (alternatives A: one class with hard-wired storage, and C: atomicity inside every repository, rejected) | Coordinator (three options)                                                                                      | Owner                                                                    |
| In-process `ReentrantReadWriteLock` in `ScoreBoard` (part of option B); known limit: one process only | Coordinator                                                                                                      | Owner (by choosing B)                                                    |
| Extra operation: team match history with statuses (`findMatchesByTeam`), in its own commit | Coordinator suggested "find the live match by team"; the owner extended it to a full history                     | Owner                                                                    |
| Teams compared by a key (trimmed, lower-cased with `Locale.ROOT`); display name kept as given; a team cannot be in two live matches | Coordinator                                                                                                      | Owner (accepted)                                                         |
| Whitespace in names includes no-break spaces (U+00A0, U+2007, U+202F) | `java-qa-engineer` found the defect                                                                              | Owner ("yes, fix it"); `java-engineer` implemented                       |
| Summary order: total score, then `startSequence` (a counter from the repository), not the clock | Total score and "most recently started first" come from the exercise; the counter was proposed by the coordinator | Owner (accepted; later asked why it exists and where it is used)         |
| Java 25 (design first said Java 21) | Owner                                                                                                            | Owner; the coordinator had advised 21 for compatibility                  |
| Plain `UUID` id inside `Match`, no `MatchId` wrapper (the coordinator's first version had a wrapper) | Owner                                                                                                            | Owner                                                                    |
| No database code in the library; a service writes its own `MatchRepository` adapter (coordinator's options: A docs only, B extra JPA/Spring modules, C contract test; A chosen) | Coordinator (options, recommended A)                                                                             | Owner                                                                    |
| No Lombok (`Match` is already a record) | Owner raised it; the coordinator recommended against                                                             | Owner (accepted and continued)                                           |
| No DTO layer in the library; `Match` is both the domain model and the public result type | Owner raised it; the coordinator recommended against a DTO                                                       | Owner ("add it" to the design)                                           |
| `getSummary()` returns an unmodifiable `List`, not a `Set` | Coordinator (explained the choice when the owner asked)                                                          | Owner (accepted)                                                         |
| Short Javadoc: one sentence of contract plus `@throws` per public method, no implementation details | Owner asked for shorter; the coordinator proposed the rule                                                       | Owner                                                                    |
| README "Using a database" section cut to one paragraph with a link to the design | Owner questioned the section; the coordinator proposed the cut                                                   | Owner                                                                    |
| No Spring or other framework in the library | The design (a non-goal from the start)                                                                           | Confirmed when the owner asked; the coordinator advised it was excessive |
| Plan executed by per-task agents with independent review, not in one session | Owner                                                                                                            | Owner                                                                    |
| Work directly on `main` without a feature branch or worktree | Owner                                                                                                            | Owner                                                                    |

## 4. Where the owner corrected or redirected the AI

- **Use the agent set.** Early on the owner reminded the coordinator that
  global agents exist for this kind of project; the work was then split
  across them.
- **Agent chain was incomplete.** After the coordinator described the
  planned chain, the owner asked where `java-qa-engineer` and
  `java-code-reviewer` were. The coordinator admitted the diagram missed
  them and `java-build-engineer`, and added a Workflow section and a fixed
  diagram to the plan.
- **Source of truth.** The owner fixed the order exercise text > design >
  plan and asked to turn the PDF into `docs/task.md` instead of keeping it
  only outside the repository (the file was removed later, see section 7). The coordinator then checked the design and
  the plan against it line by line.
- **Extra operation widened.** The coordinator offered "find the live
  match by team"; the owner asked for the whole history with statuses.
- **Java 21 to 25.** The coordinator advised staying on 21; the owner
  switched to 25 and the build, design and plan were changed.
- **`MatchId` wrapper removed.** The coordinator defended a wrapper type
  for type safety; the owner said the id is part of `Match` and will be a
  column of a `matches` table. The wrapper, its test and the plan entries
  were removed and the change went into its own documentation commit.
- **Database integration.** The owner asked how the library would be used
  with a database and then with Spring and Hibernate. The coordinator's
  first advice to wrap `ScoreBoard` calls in `@Transactional` was
  corrected by the coordinator itself in the next answer (an outer
  transaction commits after the lock is released). The owner chose "A":
  documentation only, no database code.
- **Database sketch trimmed twice.** The owner asked why an `EntityManager`
  was needed (it was not; a native `@Query` does the same), then said the
  code sketch had little to do with the library, then asked whether a
  database section was needed for this assignment at all. The README went
  from a 285-line draft to 188 lines and the database section to one
  paragraph.
- **Javadoc too bulky.** The owner asked whether such large Javadoc was
  needed and then said to shorten it; Javadoc in `ScoreBoard` was cut in
  `Add score updates and the example scenario test`, and in `MatchRepository`
  and `Match` in `Shorten Javadoc in Match and MatchRepository`.
- **Questions that led to explanations but no change.** Why the Turkish
  locale matters (`toLowerCase(Locale.ROOT)`); why `startSequence` exists
  and where it is used (the owner noticed it was unused until Task 4); why
  `getSummary()` returns a `List` rather than a `Set`; whether the library
  needs a DTO layer (no); whether to use Lombok (no); whether Spring is
  excessive (yes). Each question was answered and the design stayed as it
  was, with a documentation line added where the owner asked.
- **IDE hints.** The owner pasted two IDE inspections; the suggestion to
  annotate `serialVersionUID` with `@Serial` was applied, the `@NotNull`
  override hint on `toString()` was left alone (it would need an extra
  annotations dependency).
- **Bug found by testing, decided by the owner.** `java-qa-engineer`
  reported that no-break spaces were not trimmed; the owner decided to fix
  it rather than document it as a limit.
- **Execution model.** The owner decided that the plan is executed by
  separate agents, one per task, each with an independent review, and not
  in one long session.
- **No feature branch.** The owner chose to work directly on `main`,
  without a feature branch or a worktree.

## 5. How AI output was verified

- **Tests first, with red evidence.** The reports for Tasks 2, 4, 5, 6 and
  8 record the red run (compilation errors such as `cannot find symbol`, or
  a failing test) before the green run. Exceptions are disclosed in the reports: the
  `ExceptionsTest` class and one null-id test were written after the code
  and passed on their first run.
- **Mutation checks on key tests.** For the summary order the tie-break on
  `startSequence` was removed temporarily and two tests failed; for the
  team history the sort in `ScoreBoard` was removed temporarily and three
  tests failed; the files were restored afterwards. The reviewer also
  analysed score-update mutations (sum instead of replace, lost live
  check, new start sequence on update) and confirmed the tests catch them.
- **Independent review of every task** by `java-code-reviewer`, read-only.
  Real findings it made: a "team already playing" message that named a
  different team from run to run (depended on hash order) and tie-break
  tests that passed by chance; a missing test with several live matches in
  the repository; a README claim that a `@Version` column protects against
  lost updates across instances (it does not, because the board reads and
  saves in separate calls). All were fixed before the commit.
- **Concurrency tests without sleeps.** Start races, concurrent updates,
  readers during writes and lock release after rejected writes use latches;
  the suite was run five times in a row, and again three times after the
  whitespace fix.
- **Repeated full builds.** `./mvnw verify` with `-Xlint:all -Werror` was
  run by the implementer, by the reviewer and by the coordinator. The test
  count grew from 27 after Task 2 to 139 at the end.
- **Byte checks.** An implementer reported writing Unicode escapes in
  tests, but the files contained raw no-break space characters; the
  coordinator's check for non-ASCII bytes caught this and it was fixed. A
  later report noted that the editing tool expands such escapes, so the
  check was repeated.
- **The owner read and approved each commit** (files and message) before it
  was made, and approved each push separately.
- **Fresh-clone build.** A clone of the repository in an empty folder, at
  the last code commit (`Add team match history`), was built with
  `./mvnw -B verify`: BUILD SUCCESS, 139 tests.
- **Whole-branch review.** Before the final commits `java-code-reviewer`
  reviewed the whole branch read-only (code, tests, `README.md`,
  `docs/design.md` and this file) against the exercise text and re-ran
  `./mvnw verify`: BUILD SUCCESS, 139 tests. It found no bugs in the code;
  its findings were about wording in this file and the docs, two missing
  `@throws` lines in Javadoc and a stale line in the design, and they were
  applied.
  The tracked files were also scanned for private paths, e-mail addresses,
  secrets and build output.

## 6. Prompt history

The owner's prompts, grouped by phase. Short
confirmations ("yes, commit", "yes, push", "go ahead") are collapsed into
one line per phase. Dates are 2026-12-08 and 2026-12-09; times are the
capture times.

### Phase 1: repository setup (2026-12-08, before capture)

These prompts were typed before the capture hook existed and were recorded
by the coordinator.

- "We will need to build a project like this; let's start by creating an
  empty repository." (with the exercise attached) - Outcome: the exercise
  was read and an empty repository was created on `main`.
- Several messages about how the assistant should explain commands before
  asking for approval. Summarised in the log, not quoted - Outcome:
  assistant behaviour only, no project content.
- "You do know that we have global agents for working on this kind of
  project?" - Outcome: work split across the agent set.
- "Yes, go ahead." - Outcome: `git-repo-maintainer` set up the repository.

### Phase 2: ground rules (2026-12-08, from 20:35)

- "Every commit and every push only after my approval." - Outcome: no agent or
  coordinator commits or pushes on its own; each
  commit and each push needs the owner's approval of that specific
  action, and agent briefs say not to commit or push.
- "Work directly on main, no feature branch or worktree." - Outcome: all commits
  go straight to `main`; no feature branch and no worktree.
- "Yes, commit." "Let's push the repository to my GitHub first." - Outcome:
  first commit `Set up repository hygiene` pushed.

### Phase 3: design discussion (2026-12-08, 20:45 to 21:12)

- "Let's discuss the design." (20:45)
- "I think we need a minimal solution, since it says simple library, but
  minimal does not mean the simplest possible: we will account for corner
  cases, extensibility for the future and ease of use. Since this is a
  library, it may be used, for example, in a microservice that adds a
  database and possibly a cache." (20:49) - Outcome: scope of the design.
- "Agreed, by id is better: the order in a pair of teams can be mixed up and
  a name can be mistyped; updating by a string is worse than by id." (20:52)
    - Outcome: operations take the match id.
- "Let's take the first one. A person may not know the id, and finding a
  match by team is an obvious feature, for example for a UI. Even better:
  a team's match history, with statuses, in progress or finished." (20:55)
    - Outcome: the extra operation is the team match history.
- "Yes, that is right. We do not need to delete matches; they need
  statuses, and match history is very important." (20:56) - Outcome:
  matches are kept with a status.
- "Yes, going with B. What about the README and AI.md; do we keep a record
  there?" and "Your answers should go there too." (20:59) - Outcome: option
  B chosen; the hook that logs prompts and replies was set up.
- "Yes, connect it." "Yes, I approve." (21:03) - Outcome: design approved,
  implementation plan written.
- "What will `AI.md` contain in the end?" (21:06) - Outcome: structure of
  this file agreed.
- "Maybe we should say more about the agent stack and how their chain works
  from the plan to the implementation." (21:09) and "And where in the chain
  are the QA agent and the code reviewer?" (21:10) - Outcome: the plan got a
  Workflow section and a corrected diagram.
- Questions about where the project lives on disk and a request to move it
  to a permanent folder (21:11, 21:12) - Outcome: environment housekeeping.

### Phase 4: restoring state, design and plan committed (2026-12-08, 21:14 to 21:39)

- "Let's commit the design and the plan." "Yes, push." (21:19) - Outcome:
  `Add design document and implementation plan`.
- "Where did we stop?" (21:24) - Outcome: status summary.
- "Do you have this assignment in memory so we can come back and check
  against it?" (21:31, with the PDF) - Outcome: assignment saved to the
  coordinator's project notes.
- "We have three sources of truth: design, plan and the PDF. We must take
  them into account 100%; the PDF is the most reliable. Nothing may
  contradict the PDF." (21:33) - Outcome: order of authority, line-by-line
  check, two plan gaps found.
- "Let's convert the PDF to Markdown and include it in the repository; it
  will be easier to rely on." (21:35) - Outcome: `docs/task.md` (removed
  later, see section 7).
- Commit and push confirmations (21:37, 21:39) - Outcome:
  `Name the order of authority in the plan` (the commit that first
  carried `docs/task.md`; renamed when the file was purged from history).

### Phase 5: questions about databases and frameworks (2026-12-08, 21:46 to 21:50)

- "Now about the library: can it be used later with a database or Redis?"
  (21:46) - Outcome: yes through `MatchRepository`; two limits identified.
- "What about Spring, is it excessive?" (21:48) - Outcome: yes for this
  task; the library stays framework-free.
- "Add these two points to design section 7." (21:49) - Outcome: the
  version-field and storage-failure limits were added.
- Commit and push confirmations (21:50) - Outcome:
  `Document storage limits in the design`.

### Phase 6: Task 1, the build (2026-12-09, 16:25 to 16:50)

- "Through agents, plus let's make small commits so there is no commit of
  500+ lines." (16:25) - Outcome: per-task agents; small-commit rule.
- "Better to switch to Java 25." (16:40) - Outcome: Java 25 in the pom, the
  design and the plan; three commits proposed.
- "Yes, all three." "Yes, push." (16:42, 16:43) - Outcome: `Target Java 25`,
  `Add Maven build with Java 25 and JUnit 6`,
  `Add Maven Wrapper pinned to Maven 3.9.16`.
- "Sometimes a commit may exceed 500 lines if it is better not to split the
  code and it is logical to push it together." (16:48) - Outcome: 500
  lines became a guideline, not a hard limit.

### Phase 7: Task 2, the domain model (2026-12-09, 16:50 to 17:24)

- "By the way, why do we take the Turkish locale into account?" (16:50) -
  Outcome: explained the Turkish dotless-i problem; the test stays.
- "Why do we separate the match id and the match?" (16:59) and "That is
  excessive: the match id is part of the `Match` entity; consider that we
  will later have a separate `matches` table where they are stored. We
  want to be able to plug database work into this library." (17:01) -
  Outcome: `MatchId` removed, plain `UUID`.
- "The question is how plugging in a database will work: I do not want it
  stored in memory; I connected the library from a third-party service,
  what next?" (17:07/17:08), "For example I use Spring and Hibernate."
  (17:09), "So I cannot just connect the library; a lot has to be set up if
  I want Hibernate, JPA and Spring?" (17:12), "Then let's do A, with the
  documentation update." (17:14) - Outcome: option A (documentation only);
  design section on database use.
- "Yes, we can continue." "Yes, push." "Go ahead." (17:23, 17:24) -
  Outcome: four commits, from `Use a plain UUID as the match id and
  document database use` to `Add ScoreBoard exception hierarchy`, pushed.

### Phase 8: Tasks 3 and 4, repository and scoreboard (2026-12-09, 17:30 to 17:48)

- "Should the library have a DTO (conversion to an entity and back), or is
  that excessive?" (17:31) and "Add it." (17:32) - Outcome: no DTO layer;
  one sentence added to the design.
- "How will `startSequence` work now? I do not see it used anywhere."
  (17:34) - Outcome: explained that `ScoreBoard` uses it from Task 4.
- Commit, push and "go ahead" confirmations (17:35) - Outcome:
  `Document that the library has no DTO layer` and
  `Add match repository with in-memory implementation`.
- "Why does `getSummary` return a `List` and not a `Set`?" (17:44) -
  Outcome: a list keeps the order; unchanged.
- Commit, push and "go ahead" confirmations (17:46, 17:48) - Outcome:
  `Add scoreboard with match start and live summary`.

### Phase 9: Task 5 and documentation rules (2026-12-09, 17:50 to 19:23)

- "Do we need such large Javadoc?" and "They need shortening, they are too
  bulky." (17:55) - Outcome: Javadoc shortened, short-Javadoc rule recorded.
- "Yes, three commits." "Yes, push." (19:22, 19:23) - Outcome:
  `Add score updates and the example scenario test`,
  `Shorten Javadoc in Match and MatchRepository`,
  `Simplify the prompt history item in the AI.md plan`.

### Phase 10: Tasks 6 and 7, finishing matches and hardening (2026-12-09, 19:24 to 19:42)

- "Go ahead." (19:24), "Yes, in one." "Yes, push." "Go ahead." (19:30) -
  Outcome: `Add finishing matches with status history`; QA agent started.
- "Yes, fix it." (19:37) after the QA agent's report on no-break spaces -
  Outcome: fix by `java-engineer`, design line updated.
- "Yes, two commits." "Yes, push." "Go ahead." (19:41, 19:42) - Outcome:
  `Add concurrency tests for the scoreboard` and
  `Trim no-break spaces in team names and cover whitespace edge cases`;
  README task started.

### Phase 11: Task 9, the README (2026-12-09, 19:50 to 20:01)

- "Let's add this explanation; plus why do we need an entity manager here -
  can't we just use native JPA methods and `@Query` annotations?" (19:51,
  with the code sketch) - Outcome: explanation added to the README; the
  `EntityManager` was dropped from the sketch.
- "Why can't this be done with an interface with default methods, and in
  general there is little point in this code in our library." (19:55, with
  the sketch) and "Go ahead." (19:56) - Outcome: the code sketch was
  replaced by a short description.
- "Do we need a 'Using a database' section at all for this assignment?"
  (19:58) and "Yes, shorten." (19:59) - Outcome: one paragraph and a link
  to the design.
- "Yes, two commits." "Yes, push." (20:00, 20:01) - Outcome:
  `Correct the optimistic locking and whitespace notes in the design` and
  `Add README`.

### Phase 12: Task 8, the extra operation (2026-12-09, 20:01 to 20:08)

- "Go ahead." (20:01), "Yes, commit." "Yes, push." (20:07, 20:08) -
  Outcome: `Add team match history` as its own commit, pushed.

### Phase 13: Task 10 (2026-12-09, from 20:08)

- "Go ahead." (20:08) - Outcome: this file and the final checks. Later
  turns are not in the log used for this file.

## 7. Artifacts that guided the implementation

Tracked in the repository:

- The coding exercise itself - the highest authority. The original PDF is
  not part of the repository. A Markdown restatement, `docs/task.md`, was
  used during the work. Before submission it was removed from the
  repository and from its history (the history was rewritten, so the
  commit that introduced it was renamed and the later commit hashes
  changed), so that the repository does not republish the company's task
  text.
- `docs/design.md` - goals and non-goals, the three approaches and the
  reason B was chosen, the rules and corner cases, the summary ordering
  with the example scenario, storage, concurrency and known limits.
- `docs/plan.md` - the ten tasks with owners, the order of authority, the
  review focus (five inputs that are easy to get wrong, each pinned by a
  test), the workflow and its diagram.
- `README.md` - assumptions, reasoning, trade-offs and the extra operation,
  as the exercise requires.

Local working files that were **not** committed:

- Per-task briefs and agent reports, kept in a git-ignored working
  folder. Each brief gave an agent its task, the authority order and the
  rules (no commits, short Javadoc, test-first).
