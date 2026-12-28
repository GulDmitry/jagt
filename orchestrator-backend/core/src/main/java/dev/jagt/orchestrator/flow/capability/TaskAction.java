package dev.jagt.orchestrator.flow.capability;

import dev.jagt.orchestrator.task.ClosedTable;
import dev.jagt.orchestrator.task.TaskState;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;

/**
 * Something a human can do to one task, named once so every surface offers exactly the same set.
 * {@code id} is the wire name AND the CLI verb: one string, so a button and a typed command cannot
 * drift apart.
 */
@RequiredArgsConstructor
public enum TaskAction {
  APPROVE_PLAN(
      85,
      Group.FLOW,
      "approve-plan",
      "Approve plan",
      "tell the session the plan holds: it starts on the change the plan lists"),
  SHIP(30, Group.FLOW, "ship", "Ship", "commit, push, open or update the review request"),
  ADD_REPO(
      95,
      Group.FLOW,
      "add-repo",
      "Add repo",
      "add a repository to the task, the one the session asked for or the project you name: its"
          + " worktree is cut and the session told",
      "add-repo <ticket> [project]"),
  REMOVE_REPO(
      96,
      Group.FLOW,
      "remove-repo",
      "Remove repo",
      "close the request of a repository of the task on its host and take the repository out of the"
          + " task",
      "remove-repo <ticket> <project>"),
  SWEEP(
      10,
      Group.FLOW,
      "sweep",
      "Check review",
      "read what the pipeline and the reviewers said, the checks and open threads, relay them to"
          + " the agent"),
  DEPLOY(
      90, Group.FLOW, "deploy", "Deploy", "merge the task branch into the deploy branch and push"),
  REVERT(
      120,
      Group.FLOW,
      "revert",
      "Revert",
      "revert the last deploy's merge commit and push; earlier deploys stay live",
      "revert <ticket> [merge]"),
  HAND_OFF(
      129,
      Group.FLOW,
      "hand-off",
      "Hand to session",
      "say the task's git case to its session: the branch, the shas and the command to run"),
  TRUST(
      125,
      Group.FLOW,
      "trust",
      "Trust git",
      "adopt the git config and hooks jagt found changed, as they are now"),
  LIFT(
      127,
      Group.FLOW,
      "lift",
      "Lift stop",
      "lift the stop on this task: auto-review and the arbiter may move it again; a repeated"
          + " failure restarts the session on the next model tier"),
  PAUSE(
      126,
      Group.FLOW,
      "pause",
      "Pause",
      "pause this task: nothing of jagt runs on it until you lift the stop"),
  APPROVE_POST(
      124,
      Group.FLOW,
      "approve-post",
      "Approve post",
      "send the tracker writes waiting for your approval: each is sent once"),
  SHELVE(
      128,
      Group.TOOL,
      "shelve",
      "Shelve",
      "set the task on the shelf, the closed group at the list's end, until you take it back"),
  DONE(
      130,
      Group.FLOW,
      "done",
      "Done",
      "kill the session, delete the worktree, drop the task; the branch is kept"),
  SCENARIOS(
      65,
      Group.TOOL,
      "scenarios",
      "Scenarios",
      "open an interactive acceptance session on this ticket, before its deploy"),
  RUN(
      66,
      Group.SESSION,
      "run",
      "Run",
      "type a shell line into the session behind its CLI's shell escape",
      "run <ticket>"),
  FOCUS(70, Group.TOOL, "focus", "Focus", "open the agent's terminal window"),
  CODE(
      50,
      Group.TAB,
      "code",
      "Code",
      "open every worktree in the editor; its uncommitted-changes view is the live diff",
      "code <ticket> [diff]"),
  DIFF(
      60,
      Group.TAB,
      "diff",
      "Diff",
      "show every repository's diff against the branch its request targets"),
  RESPAWN(
      110,
      Group.TOOL,
      "respawn",
      "Restart agent",
      "start a new agent session in the same worktree"),
  REFRESH(
      111,
      Group.SESSION,
      "refresh",
      "Refresh files",
      "copy the base repository's gitignored files that worktree.copyGlobs names into every"
          + " worktree of the task again, replacing what is there");

  /**
   * Actions that only LOOK at a task — not the same question as which half of the card renders
   * them.
   */
  private static final Set<TaskAction> READ_ONLY = EnumSet.of(FOCUS, CODE, DIFF);

  /** Verbs whose one argument is a line a session is typed, never a project. */
  private static final Set<TaskAction> TAKES_A_LINE = EnumSet.of(RUN);

  private static final Set<TaskAction> NAMES_A_PROJECT = EnumSet.of(ADD_REPO, REMOVE_REPO, REVERT);

  /** Verbs a human types with what they act on, so no card carries a button for them. */
  private static final Set<TaskAction> TYPED = EnumSet.of(REMOVE_REPO, HAND_OFF);

  /** Verbs a human may keep from one task: a card offers them, one interceptor refuses them. */
  private static final Set<TaskAction> WITHHOLDABLE = EnumSet.of(DEPLOY);

  /** The verb a task needs most often. */
  private static final Set<TaskAction> ON_ROW = EnumSet.of(FOCUS);

  /** The verb that ends the task. */
  private static final Set<TaskAction> APART = EnumSet.of(DONE);

  /** Verbs a card keeps behind one overflow unless they are the highlighted move. */
  private static final Set<TaskAction> RARE = EnumSet.of(RESPAWN, REVERT, SHELVE);

  /**
   * One letter a key runs the verb by on an open task; a verb that cannot be taken back has none.
   */
  private static final Map<TaskAction, String> KEYS =
      Map.of(SWEEP, "r", SHIP, "s", DEPLOY, "d", REVERT, "v", FOCUS, "f");

  /** Spellings a verb was renamed from: accepted wherever one is typed, advertised nowhere. */
  private static final Map<String, TaskAction> RENAMED = Map.of("review", SWEEP, "ide", CODE);

  /** Mapping a retired verb onto a live command is the one guess that could be destructive. */
  private static final Map<String, String> RETIRED =
      Map.of(
          "prune",
          "jagt has no `prune`: cleaning up a merged branch is that one task's business, and yours"
              + " to do with git.");

  private static final Confirmation UNASKED = (_, _, _) -> Optional.empty();

  private static final Map<TaskAction, Confirmation> CONFIRMATIONS =
      ClosedTable.over(
          TaskAction.class,
          Map.ofEntries(
              Map.entry(
                  DEPLOY,
                  (_, taskId, lines) ->
                      Optional.of("Deploy " + taskId + "?\n\nThis merges and pushes:\n" + lines)),
              Map.entry(
                  REVERT,
                  (_, taskId, lines) ->
                      Optional.of(
                          "Revert "
                              + taskId
                              + "?\n\nThis pushes a revert commit to:\n"
                              + lines
                              + "\n\n"
                              + "Only the LAST deploy comes out; earlier rounds stay live."
                              + " The task branch keeps every commit.")),
              Map.entry(
                  DONE,
                  (action, taskId, _) ->
                      Optional.of(action.label + " " + taskId + "?\n\n" + action.hint)),
              Map.entry(APPROVE_PLAN, UNASKED),
              Map.entry(SHIP, UNASKED),
              Map.entry(ADD_REPO, UNASKED),
              Map.entry(REMOVE_REPO, UNASKED),
              Map.entry(SWEEP, UNASKED),
              Map.entry(HAND_OFF, UNASKED),
              Map.entry(TRUST, UNASKED),
              Map.entry(APPROVE_POST, UNASKED),
              Map.entry(LIFT, UNASKED),
              Map.entry(PAUSE, UNASKED),
              Map.entry(SHELVE, UNASKED),
              Map.entry(SCENARIOS, UNASKED),
              Map.entry(RUN, UNASKED),
              Map.entry(FOCUS, UNASKED),
              Map.entry(CODE, UNASKED),
              Map.entry(DIFF, UNASKED),
              Map.entry(RESPAWN, UNASKED),
              Map.entry(REFRESH, UNASKED)));

  private final int rank;
  private final Group group;
  private final String id;
  private final String label;
  private final String hint;
  private final String usage;

  TaskAction(int rank, Group group, String id, String label, String hint) {
    this(rank, group, id, label, hint, id + " <ticket>");
  }

  public Group group() {
    return group;
  }

  /** Where the verb sorts among every verb, global commands included: most-used lowest. */
  public int rank() {
    return rank;
  }

  /**
   * What a surface asks before sending this press, or empty: only a press that cannot be taken back
   * is asked. {@code targets} names, one line per repository, the branch the press writes.
   */
  public Optional<String> confirmation(String taskId, List<String> targets) {
    return ClosedTable.row(CONFIRMATIONS, this).of(this, taskId, String.join("\n", targets));
  }

  /**
   * Whether this action changes nothing, so nothing else being in flight is a reason to refuse it.
   */
  public boolean readOnly() {
    return READ_ONLY.contains(this);
  }

  /** Whether a human may type a project after the ticket. */
  public boolean takesProject() {
    return NAMES_A_PROJECT.contains(this);
  }

  /** Whether the one argument after the ticket is a line typed into the session. */
  public boolean takesLine() {
    return TAKES_A_LINE.contains(this);
  }

  /** Whether a human may withhold this verb from one task. */
  public boolean withholdable() {
    return WITHHOLDABLE.contains(this);
  }

  /** Whether this verb is only ever typed: a card offers no button for it. */
  public boolean typed() {
    return TYPED.contains(this);
  }

  public boolean onRow() {
    return ON_ROW.contains(this);
  }

  public boolean apart() {
    return APART.contains(this);
  }

  public boolean rare() {
    return RARE.contains(this);
  }

  /** Empty where no key runs the verb. */
  public String key() {
    return KEYS.getOrDefault(this, "");
  }

  public String id() {
    return id;
  }

  public String label() {
    return label;
  }

  /** The label of this press on {@code task}: the shelve verb turns to its take-back. */
  public String label(TaskState task) {
    return this == SHELVE && task.ticket().shelved() ? "Unshelve" : label;
  }

  public String hint() {
    return hint;
  }

  /**
   * The hint of this press on {@code task}: the plan verb says which plan waits, the post verb
   * which writes, the shelve verb which way it turns.
   */
  public String hint(TaskState task) {
    if (this == APPROVE_PLAN) {
      return (task.gate().planApproved() ? "a later plan waits: " : "the first plan waits: ")
          + hint;
    }
    if (this == APPROVE_POST) {
      return hint + ": " + task.ticket().drafts();
    }
    if (this == SHELVE && task.ticket().shelved()) {
      return "take the task back from the shelf into its own group";
    }
    return hint;
  }

  /** What a human types: the verb and its argument, not prose. */
  public String usage() {
    return usage;
  }

  /**
   * The action for a wire id, or empty — an unknown id from a URL must never resolve to something
   * else.
   */
  public static Optional<TaskAction> byId(String id) {
    return Arrays.stream(values()).filter(action -> action.id.equals(id)).findFirst();
  }

  /**
   * The action a retired spelling names, or empty. Case and padding are normalized HERE, never per
   * surface.
   */
  public static Optional<TaskAction> byRetiredVerb(String verb) {
    return verb == null
        ? Optional.empty()
        : Optional.ofNullable(RENAMED.get(verb.strip().toLowerCase(Locale.ROOT)));
  }

  /** Why a verb that was retired without a successor does nothing, or empty. */
  public static Optional<String> whyRetired(String verb) {
    return verb == null
        ? Optional.empty()
        : Optional.ofNullable(RETIRED.get(verb.strip().toLowerCase(Locale.ROOT)));
  }

  /** What this action also answers to, for a surface that must accept what it does not offer. */
  public List<String> retiredVerbs() {
    return RENAMED.entrySet().stream()
        .filter(renamed -> renamed.getValue() == this)
        .map(Map.Entry::getKey)
        .sorted()
        .toList();
  }

  /**
   * Which half of a card an action belongs to: FLOW moves the task along its life, closing it
   * included; TOOL only looks at what is already there, starts the same agent again, or sets the
   * task aside on the board without changing it; SESSION is drawn on the Session tab, never on a
   * card; TAB is what a tab of the open task already shows, so only a typed command and the palette
   * run it.
   */
  public enum Group {
    FLOW("flow"),
    TOOL("tool"),
    SESSION("session"),
    TAB("tab");

    private final String id;

    Group(String id) {
      this.id = id;
    }

    public String id() {
      return id;
    }
  }

  @FunctionalInterface
  private interface Confirmation {

    Optional<String> of(TaskAction action, String taskId, String lines);
  }
}
