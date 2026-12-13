# AI usage

How AI tools were used on the Live Football World Cup Scoreboard exercise:
a summary, the prompt history with its context, and the artifacts that
guided the implementation.

It is compiled from a local log that a hook kept while the work was done.
Section 6 marks what the log does not cover. "The owner" is the person who
owns the repository and made every decision that matters; "the coordinator"
is the main AI assistant session.

## 1. Summary

The tool was Claude Code (desktop app). The coordinator ran on Claude Sonnet
5.5 and dispatched specialised subagents one task at a time, each on the
model set in its agent definition.

1. The owner and the coordinator discussed the design, which became
   `docs/design.md` and then `docs/plan.md`, ten test-first tasks.
2. Subagents wrote the Maven build, the code and the tests. A read-only
   reviewer checked each task before a commit was proposed.
3. Hardening tests found that no-break spaces were not trimmed from team
   names; the owner had it fixed.
4. The README and this file were written from the code and the design, and
   the whole branch was reviewed and built from a fresh clone.

## 2. AI workflow

### Agents

| Agent | Responsibility | May not |
|---|---|---|
| Coordinator (main session) | Talks to the owner; writes the design and the plan (and `docs/task.md`, removed later); briefs agents and checks their reports; applied a few small review fixes itself | Commit or push without the owner's approval of that action |
| `git-repo-maintainer` | `.gitignore`, `.gitattributes`, commit proposals (Tasks 1 and 2), README, this file, fresh-clone check, tracked-files scan | Write production code, tests or build files; commit or push without approval |
| `java-build-engineer` | `pom.xml` and the Maven Wrapper (Task 1) | Commit; install a JDK or Maven |
| `java-engineer` | Production code and unit tests (Tasks 2 to 6 and 8, the whitespace fix) | Touch build files or `docs/`; commit or push |
| `java-qa-engineer` | Concurrency and edge-case tests (Task 7) | Change anything but test sources; production bugs are reported to the owner |
| `java-code-reviewer` | Review of each task against the exercise, design and plan; review of the README and the branch | Edit or commit anything |

The main session ran the commit commands after the owner's approval.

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

The whole-branch review ran after the fresh-clone build and the first draft of
this file.

### Control gates

- The owner approves every commit and every push, one at a time.
- Commits stay small: about 500 lines at most, unless the code is logically
  inseparable.
- Implementers show a failing run before the passing one.
- `./mvnw verify` with `-Xlint:all -Werror` passes before each commit.
- A read-only reviewer checks each task before its commit is proposed.
- Changed source files are checked for carriage returns and non-ASCII bytes.
- A hook logs the owner's prompts and the assistant's final replies.

## 3. Decisions

| Decision | Proposed by | Decided by |
|---|---|---|
| Minimal but robust library: corner cases handled, extensible, easy to use, embeddable in a microservice with a database | Owner | Owner |
| Operations take the match id, not a pair of team names (avoids team-order mix-ups and typos) | Owner | Owner |
| Matches are never deleted; each is LIVE or FINISHED | Owner | Owner |
| Scores are absolute and can go down (VAR); negative rejected | Coordinator | Owner (accepted) |
| Structure "B": rules in `ScoreBoard`, storage behind `MatchRepository`, immutable `Match` snapshots (A: one class with hard-wired storage, and C: atomicity inside every repository, rejected) | Coordinator (three options) | Owner |
| `ReentrantReadWriteLock` in `ScoreBoard`; known limit: one process only | Coordinator | Owner (by choosing B) |
| Extra operation: team match history (`findMatchesByTeam`), in its own commit | Coordinator suggested "find the live match by team"; the owner extended it to a full history | Owner |
| Teams compared by a key (trimmed, lower-cased with `Locale.ROOT`); a team cannot be in two live matches | Coordinator | Owner (accepted) |
| No-break spaces (U+00A0, U+2007, U+202F) count as white space | `java-qa-engineer` found the defect | Owner |
| Summary order: total score, then `startSequence` (a counter from the repository), not the clock | The exercise (order); coordinator (counter) | Owner (accepted) |
| Java 25 (design first said 21) | Owner | Owner; the coordinator had advised 21 for compatibility |
| Plain `UUID` id in `Match`; the coordinator's `MatchId` wrapper removed | Owner | Owner |
| No database code in the library (options: docs only, extra JPA/Spring modules, contract test) | Coordinator (recommended docs only) | Owner |
| No Lombok (`Match` is already a record) | Owner raised it; the coordinator advised against | Owner |
| No DTO layer; `Match` is the domain model and the public result type | Owner raised it; the coordinator advised against a DTO | Owner |
| `getSummary()` returns an unmodifiable `List`, not a `Set` | Coordinator | Owner (accepted) |
| Short Javadoc: one sentence of contract plus `@throws` per public method | Owner asked for shorter; coordinator proposed the rule | Owner |
| README "Using a database" cut to a short section with a link to the design | Owner questioned it; coordinator proposed the cut | Owner |
| No Spring or other framework | The design | Confirmed when the owner asked |
| Plan executed by per-task agents with independent review | Owner | Owner |
| Work directly on `main`, no feature branch or worktree | Owner | Owner |

## 4. Where the owner corrected or redirected the AI

Corrections not already covered by the table above:

- The owner reminded the coordinator that global agents exist for this kind
  of project; the work was then split across them.
- The owner asked where `java-qa-engineer` and `java-code-reviewer` were in
  the planned chain. The coordinator had left them and `java-build-engineer`
  out, and fixed the plan.
- The owner fixed the order exercise text > design > plan, and the
  coordinator checked the design and the plan against it line by line.
- The coordinator first advised wrapping `ScoreBoard` calls in
  `@Transactional`, then corrected itself: an outer transaction commits after
  the lock is released.
- The owner questioned the database code sketch three times (the
  `EntityManager`, its relevance, the whole section). The README draft went
  from 285 to 188 lines.
- Of two IDE inspections the owner pasted, `@Serial` on `serialVersionUID`
  was applied and `@NotNull` on `toString()` was not, since it needs an extra
  dependency.

## 5. How AI output was verified

- The reports for Tasks 2, 4, 5, 6 and 8 record the failing run before the
  passing one. The `ExceptionsTest` class and one null-id test were written
  after the code and passed on their first run.
- Mutation checks: removing the `startSequence` tie-break failed two tests,
  and removing the history sort failed three. The reviewer also analysed
  score-update mutations and confirmed the tests catch them.
- Reviews found a "team already playing" message that depended on hash order,
  tie-break tests that passed by chance, a missing repository test with
  several live matches, and a README claim that a `@Version` column prevents
  lost updates across instances. All were fixed before the commit.
- Concurrency tests use latches, not sleeps. They were run five times in a
  row, and three more after the whitespace fix.
- An implementer reported writing Unicode escapes, but the files contained raw
  no-break spaces; the byte check caught it.
- The whole-branch review found no bugs in the code. Its findings (wording,
  two missing `@throws` lines, a stale design line) were applied, apart from a
  few cosmetic ones.
- A fresh clone at `Add team match history` built with `./mvnw -B verify`:
  139 tests passed. The tracked files were scanned for private paths, e-mail
  addresses, secrets and build output.

## 6. Prompt history

The owner's prompts, grouped by phase. Short
confirmations ("yes, commit", "yes, push", "go ahead") are collapsed into
one line per phase. Each phase heading gives its date; times are the capture
times. Commit names in the outcomes are the original ones. The 33 commits
were later squashed into 12, and only some names survived:
`Set up repository hygiene`, `Add design document and implementation plan`,
`Add finishing matches with status history`, `Add README` and
`Add team match history`.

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
  a name can be mistyped; updating by a string is worse than by id." (20:52) -
  Outcome: operations take the match id.
- "Let's take the first one. A person may not know the id, and finding a
  match by team is an obvious feature, for example for a UI. Even better:
  a team's match history, with statuses, in progress or finished." (20:55) -
  Outcome: the extra operation is the team match history.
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

### Phase 14: documentation rewrite (2026-12-13)

- "We wrote new documentation instructions and connected the humanizer skill;
  audit all the documentation and shorten or rewrite it under the new
  rules." - Outcome: `README.md` and this file were rewritten and checked
  against the code.
- "Remove the stale bits from design.md." - Outcome: three leftovers from the
  planning stage were removed.

### Phase 15: test audit (2026-12-13)

- "We have new rules about tests; let's audit them, rewrite the ones that are
  too long and delete the unnecessary ones and duplicates." - Outcome:
  `java-qa-engineer`, now named `jvm-qa-engineer`, cut the suite from 142 to
  46 tests and checked it with mutation runs on a copy of the project; a
  read-only reviewer checked the diff. The files and test counts named in
  section 5 describe the suite before this change.

## 7. Artifacts that guided the implementation

The coding exercise is the highest authority. Its PDF is not part of the
repository. A Markdown restatement, `docs/task.md`, was used during the work
and removed before submission, also from the history, so that the repository
does not republish the company's task text. The rewrite renamed the commit
that introduced it and changed later commit hashes.

Tracked in the repository:

- `docs/design.md`: goals, the three approaches, rules and corner cases,
  ordering, storage, concurrency and known limits.
- `docs/plan.md`: ten tasks with owners, the order of authority, five
  easy-to-get-wrong inputs each pinned by a test, and the workflow.
- `README.md`: assumptions, reasoning, trade-offs and the extra operation.

Not committed: per-task briefs and agent reports in a git-ignored folder.
Each brief gave an agent its task, the order of authority and the rules (no
commits, short Javadoc, test-first).
