# The board's UX architecture

[← design code](../design.md) · [AGENTS.md](../../../AGENTS.md) · [marks and elements](../design-elements.md)

**This page decides a screen question before it reaches the owner.** AGENTS.md "Interfaces" holds the surface rules and
[`design`](../design.md) the colours and marks: they are never restated here. A peer's pattern is taken wherever it scores better.

## The journeys

Each is scored by the `ux-review` skill: its steps from start to end, Nielsen's severity per finding, a score per journey.

| journey | the human wants to |
|---------|--------------------|
| see what needs me | know in one glance which tasks wait on them |
| come back and see what changed | learn what moved while they were away |
| find a task | reach one task among many |
| see what is going on now | read what each working agent does |
| answer a session | reply to a question without leaving its context |
| review, ship and deploy | take a finished task to the base branch |
| start a task | open a task from an idea or a ticket |
| find why a task stopped | read the cause and the one move that resumes it |

## The principles

- **One control per question**: two controls for one answer make the human learn both and wonder which is right.
- **The move comes first**: the next move leads the verbs, so the eye lands on it.
- **A destructive verb stands apart from the affirmative one**: a slip beside the primary button must not lose work.
- **Rare verbs sit behind one overflow**: it lists every verb it holds with its key; the palette still reaches all.
- **A verb behind the overflow stays in sight**: hiding it turns "rare" into "gone".
- **An answer stands next to its question, with the focus**: scrolling away from the question breaks the thought.
- **A working task shows what its agent does now, muted**: a clock alone sends the human into the task to learn it.
- **A count names what it counts**: a bare number leaves the human to guess which statuses it adds up.
- **Focus starts on the likely control, Enter submits, Esc backs out**: the keyboard path is the fast path.
- **In-flight feedback follows the duration**: none under 100 ms, a disabled control under 1 s, a spinner under 3 s, a stage label past it.
- **A back-out path is quiet**: leaving a form costs no confirm and no mark, unless the leave loses typed work.
- **A stop says its cause once, and what lifting it does**: a cause said twice hides the line that differs; a bare lift leaves its effect to a guess.
- **A row's title clips last**: a badge ends in `…` before the title does, so two tasks stay told apart by their titles.
- **Copy claims only what the state shows**: a sentence that outruns the state teaches the human to distrust the next one.

## The standard

Nielsen's ten heuristics and WCAG 2.2 AA are the floor ([0180](../../decisions/0180-each-spheres-industry-standard-is-jagts-floor.md)).
A principle above refines them for this board, and a finding names its heuristic and the principle it breaks.
