package dev.jagt.orchestrator.flow.view;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.flow.Move;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.session.Silence;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import dev.jagt.orchestrator.task.plan.NoteChoices;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.session.Session;
import dev.jagt.orchestrator.task.stop.RefusalKind;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;

/**
 * One task as a human surface sees it: ONE projection for every front-end. Serialized straight to
 * JSON, which is why the actions carry their wire ids and labels rather than an enum name.
 */
public record TaskView(
    @JsonUnwrapped Identity identity,
    @JsonUnwrapped Standing standing,
    @JsonUnwrapped Ask asking,
    @JsonUnwrapped Request request,
    @JsonUnwrapped Replies replies,
    @JsonUnwrapped Delivery delivery,
    @JsonUnwrapped Rights rights,
    @JsonUnwrapped Live live) {

  /** This view with the rights the human keeps on the task, read from the Master's profile. */
  public TaskView withKept(List<String> kept) {
    return new TaskView(
        identity,
        standing,
        asking,
        request,
        replies,
        delivery,
        new Rights(rights.handed(), kept),
        live);
  }

  /**
   * This view with the time the session's cache goes cold, kept only where the move is the human's:
   * an answer typed after it starts a fresh session.
   */
  public TaskView showingColdAt(long coldAt) {
    long kept = owner() == Owner.YOU ? coldAt : 0;
    return withLive(
        new Live(
            kept, live.activity(), live.asking(), live.options(), live.pick(), live.roleResults()));
  }

  /** This view with what each enabled checker's last check found on the deploy's tip. */
  public TaskView withRoleResults(List<RoleResult> results) {
    return withLive(
        new Live(
            live.coldAt(), live.activity(), live.asking(), live.options(), live.pick(), results));
  }

  /** This view with the last screen line of its working agent. */
  public TaskView withActivity(@Nullable String line) {
    return withLive(
        new Live(
            live.coldAt(), line, live.asking(), live.options(), live.pick(), live.roleResults()));
  }

  /** This view with the options the session offered, kept only where the move is the human's. */
  public TaskView withChoices(NoteChoices choices) {
    NoteChoices kept = owner() == Owner.YOU ? choices : NoteChoices.NONE;
    return withLive(
        new Live(
            live.coldAt(),
            live.activity(),
            live.asking(),
            kept.options(),
            kept.pick(),
            live.roleResults()));
  }

  private TaskView withLive(Live next) {
    return new TaskView(identity, standing, asking, request, replies, delivery, rights, next);
  }

  public String id() {
    return identity.id();
  }

  public @Nullable String alias() {
    return identity.alias();
  }

  public @Nullable String project() {
    return identity.project();
  }

  public @Nullable String title() {
    return identity.title();
  }

  public @Nullable String ticketUrl() {
    return identity.ticketUrl();
  }

  public TaskStatus status() {
    return standing.status();
  }

  public String statusLabel() {
    return standing.statusLabel();
  }

  public static String statusLabelOf(TaskState task, RoundState round) {
    if (task.work().paused()) {
      return "‖ paused";
    }
    if (round.arbiterReading() || StopHold.of(task, round.arbiter()) == StopHold.ARBITER) {
      return "master review";
    }
    if (task.standing().status() == TaskStatus.IN_PROGRESS && commandInFlight(task)) {
      return "agent working, running a command";
    }
    return task.placement().requestsMerged()
            && HandOverStatuses.awaitsApproval(task.standing().status())
        ? "merged"
        : task.standing().status().label();
  }

  private static boolean commandInFlight(TaskState task) {
    Session session = task.work().session();
    return session.command() != null && session.quietSince() == 0 && session.halt() == null;
  }

  public Map<String, String> confirmations() {
    return asking.confirmations();
  }

  public @Nullable String waiting() {
    return asking.waiting();
  }

  public Owner owner() {
    return standing.owner();
  }

  public Attention attention() {
    return standing.attention();
  }

  public List<Step> history() {
    return standing.history();
  }

  public @Nullable Stop stop() {
    return standing.stop();
  }

  public @Nullable String ask() {
    return asking.ask();
  }

  public List<ActionView> actions() {
    return asking.actions();
  }

  public String detail() {
    return asking.detail();
  }

  public @Nullable String reviewRequestUrl() {
    return request.reviewRequestUrl();
  }

  public long requestOpenedAt() {
    return request.requestOpenedAt();
  }

  public @Nullable Boolean approved() {
    return request.approved();
  }

  public Pipeline pipeline() {
    return request.pipeline();
  }

  public @Nullable String pipelineSaid() {
    return request.pipelineSaid();
  }

  public boolean draftedReplies() {
    return replies.draftedReplies();
  }

  public List<RepoView> repos() {
    return delivery.repos();
  }

  public boolean deployed() {
    return delivery.deployed();
  }

  private static boolean due(TaskState task, Move move) {
    return StageStatuses.checkedWhereItLanded(task.standing().status())
        || move.primary() == TaskAction.SHIP
        || move.primary() == TaskAction.SWEEP
        || move.primary() == TaskAction.DEPLOY;
  }

  public static TaskView of(
      FlowRules rules,
      String id,
      TaskState task,
      RoundState round,
      @Nullable AutoReviewWatch autoReview,
      Map<String, String> deployBranches) {
    boolean draftedReplies = round.draftedReplies();
    Stop stop = Stop.of(task.work().stop());
    Facts projected = Facts.projected(task).withReach(round.reach());
    AutoReviewWatch watch = autoReview == null ? AutoReviewWatch.none() : autoReview;
    Move move =
        Move.forTask(
            rules,
            task.standing().status(),
            projected.withDelivery(projected.delivery().withShippedNoRequest(round.requestless())),
            round,
            Silence.silent(task),
            watch);
    boolean deployed = Facts.deployLive(task);
    DashboardLine.Line line =
        DashboardLine.forTask(
            task,
            webLink(task.placement().mrUrl()),
            round.reach().sessionHeld(),
            due(task, move) ? round.reach().waitsOn() : null);
    List<ActionView> actions =
        move.actions().stream()
            .filter(action -> !action.typed())
            .map(action ->
                new ActionView(
                    action.id(),
                    action.label(task),
                    action.hint(task),
                    action.key(),
                    new ActionView.Emphasis(
                        action == move.primary() && move.owner() == Owner.YOU,
                        deployed && action == TaskAction.DEPLOY,
                        action.readOnly()),
                    ActionView.Placement.of(action)))
            .toList();
    return new TaskView(
        new Identity(
            id,
            task.ticket().alias(),
            task.project(),
            task.ticket().title(),
            webLink(task.ticket().ticketUrl()),
            task.work().tier() != null && task.work().tier().raised()
                ? task.work().tier().current()
                : null,
            task.gate().refusals().getOrDefault(RefusalKind.READ_GATE, 0)),
        new Standing(
            task.standing().status(),
            statusLabelOf(task, round),
            move.phase(),
            move.owner(),
            move.attention(),
            task.standing().statusSince(),
            stepsOf(task),
            stop),
        new Ask(
            asked(move, stop),
            move.hint(),
            actions,
            CardReadings.confirmations(id, task, deployBranches),
            line.text(),
            line.kind(),
            CardReadings.waiting(task),
            Facts.unverifiedStands(task) ? task.checks().unverified() : List.of()),
        new Request(
            webLink(task.placement().mrUrl()),
            task.placement().hasReviewRequest() ? task.round().requestOpenedAt() : 0,
            task.placement().hasReviewRequest()
                ? task.checks().approvedRead(task.round().approved())
                : null,
            CardReadings.pipeline(task),
            CardReadings.said(task),
            task.checks().unread()),
        new Replies(
            draftedReplies,
            round.file().writtenAt(),
            round.file().blocks(),
            watch,
            task.gate().switches()),
        new Delivery(
            task.repos().stream()
                .map(repo -> new RepoView(repo.project(), webLink(repo.mrUrl())))
                .toList(),
            deployed,
            task.ticket().shelved(),
            PartView.of(task),
            task.ticket().withheld()),
        new Rights(task.work().arbiterOrNone().handed(), List.of()),
        new Live(
            0,
            null,
            move.owner() == Owner.YOU && DashboardLine.asking(task),
            List.of(),
            null,
            List.of()));
  }

  private static List<Step> stepsOf(TaskState task) {
    List<Step> steps =
        task.standing().history().stream()
            .map(change ->
                new Step(
                    change.status(),
                    change.status().label(),
                    change.at(),
                    change.origin(),
                    change.why(),
                    change.role()))
            .collect(Collectors.toCollection(ArrayList::new));
    TaskStop stop = task.work().stop();
    if (task.work().paused() && stop != null) {
      steps.add(
          new Step(task.standing().status(), "‖ paused", stop.at(), null, stop.evidence(), null));
    }
    return steps;
  }

  private static @Nullable String asked(Move move, @Nullable Stop stop) {
    return stop != null
            && stop.kind() != TaskStop.Trigger.Kind.PAUSE
            && move.primary() == TaskAction.LIFT
        ? move.ask() + " — " + stop.reason()
        : move.ask();
  }

  /**
   * A link a page can put in an {@code href}, or nothing. Neither URL is jagt's own, so a {@code
   * javascript:} or {@code data:} URL would run on the page that renders it; anything but http(s)
   * is dropped, not escaped.
   */
  private static @Nullable String webLink(@Nullable String url) {
    if (url == null) {
      return null;
    }
    String trimmed = url.strip();
    boolean web =
        trimmed.regionMatches(true, 0, "http://", 0, 7)
            || trimmed.regionMatches(true, 0, "https://", 0, 8);
    return web ? trimmed : null;
  }

  public record Identity(
      String id,
      @Nullable String alias,
      @Nullable String project,
      @Nullable String title,
      @Nullable String ticketUrl,
      @Nullable String tier,
      // The calls of a Master read for this task the read gate refused.
      int masterRefusals) {}

  public record Standing(
      TaskStatus status,
      // The same status in words a human needs no glossary for; the enum name stays the wire value.
      String statusLabel,
      Phase phase,
      Owner owner,
      // How loudly it asks: what the header counts and what the own-move filter keeps.
      Attention attention,
      // Since when it has been in THIS status — not the activity stamp a keep-alive bumps.
      long statusSince,
      List<Step> history,
      // Why jagt stopped it; null while it is not stopped.
      @Nullable Stop stop) {}

  public record Ask(
      // WHICH act is wanted, short enough for a chip; null exactly when the tier above is NONE.
      @Nullable String ask,
      String hint,
      List<ActionView> actions,
      // Keyed by action id for every verb asked before it is sent, offered on this card or not.
      Map<String, String> confirmations,
      String detail,
      DashboardLine.Kind detailKind,
      // What the session waits on and when jagt next says so; null while it does not wait.
      @Nullable String waiting,
      // The checks nobody ran while the fact stands; empty otherwise.
      List<String> unverified) {}

  public record Request(
      @Nullable String reviewRequestUrl,
      // When the code host says the review request was opened; 0 = no request, or no read has said
      // yet.
      long requestOpenedAt,
      // Whether the request is approved; null until a read has said. No status can answer this.
      @Nullable Boolean approved,
      // `pipeline` is the verdict anything decides on; `pipelineSaid` is the host's own wording,
      // for display.
      Pipeline pipeline,
      @Nullable String pipelineSaid,
      // Whether the newest round could not read them, so the verdict above is an older round's.
      boolean pipelineUnread) {}

  public record Replies(
      // Drafted review replies are waiting in the worktree; read on the record, so no page is sent
      // it.
      @JsonIgnore boolean draftedReplies,
      // When the drafted replies were last written; 0 while none stand.
      long repliesWrittenAt,
      // The drafted replies a human may post from the board; empty while none stand.
      List<RoundState.DraftedBlock> draftedBlocks,
      AutoReviewWatch autoReview,
      // What the session judged on each switch that was on: name to "yes — why" or "no — why".
      Map<String, String> switches) {}

  public record Rights(
      // The plan-gate rights the human handed to the Master on this task alone.
      List<String> handed,
      // The rights the human still keeps on this task, `mine` less those handed; empty unless the
      // Master acts.
      List<String> kept) {}

  public record Live(
      // The epoch millis the session's prompt cache goes cold, past it an answer starts a fresh
      // session; 0 where the move is not the human's, the lifetime is off or the session signed
      // nothing.
      long coldAt,
      // The last non-blank line of the session's screen while its agent works; null otherwise.
      @Nullable String activity,
      // Whether the session questions the human and the move is theirs: the message line stands
      // under the question.
      boolean asking,
      // The answers the session wrote in its notes for that question, and the one it picked.
      List<String> options,
      @Nullable String pick,
      // One per enabled checker whose last check ended on the deploy's tip; empty otherwise.
      List<RoleResult> roleResults) {}

  /** {@code url} is the environment the check read, blank where none was named. */
  public record RoleResult(String role, AcceptanceEnding ending, String sha, String url, long at) {}

  public record Delivery(
      // A single-repo task has one entry, so nothing needs a second shape for the ordinary case.
      List<RepoView> repos,
      // Whether its code is on a shared branch RIGHT NOW; only a revert takes it back off.
      boolean deployed,
      // Whether the human set it on the shelf; the server keeps it, so every browser agrees.
      boolean shelved,
      // Empty unless the approved plan split the task: its one row holds them.
      List<PartView> parts,
      // The ids of the verbs the human keeps from this task; empty unless one does.
      List<String> withheld) {}

  /**
   * {@code reason} is the stop in a few words, {@code evidence} what it saw, {@code next} what a
   * human reads after, {@code triage} the read of the stop as one line, blank until made.
   */
  public record Stop(
      TaskStop.Trigger.Kind kind,
      String reason,
      String evidence,
      String next,
      long at,
      String triage) {

    static @Nullable Stop of(@Nullable TaskStop stop) {
      return stop == null
          ? null
          : new Stop(
              stop.trigger().kind(),
              stop.trigger().reason(),
              stop.evidence(),
              stop.trigger().next(),
              stop.at(),
              stop.triage() == null ? "" : stop.triage().line());
    }
  }

  /** One status the task passed through, in the words the board shows it by. */
  public record Step(
      TaskStatus status,
      String label,
      long at,
      @Nullable ActionOrigin origin,
      @Nullable String why,
      @Nullable String role) {}

  /**
   * {@code primary} = the move's own verb, and the move is the human's: where an agent holds it
   * nothing is filled. {@code again} = this verb has already run and what it did is still live, so
   * pressing it repeats it. Built in one place from a verb with every field set, so no field is
   * ever left to a default.
   */
  public record ActionView(
      String id,
      String label,
      String hint,
      String key,
      @JsonUnwrapped Emphasis emphasis,
      @JsonUnwrapped Placement placement) {

    public boolean primary() {
      return emphasis.primary();
    }

    public boolean again() {
      return emphasis.again();
    }

    public String group() {
      return placement.group();
    }

    public boolean onRow() {
      return placement.onRow();
    }

    public boolean apart() {
      return placement.apart();
    }

    public record Emphasis(boolean primary, boolean again, boolean readOnly) {}

    public record Placement(String group, boolean onRow, boolean apart, boolean rare) {

      static Placement of(TaskAction action) {
        return new Placement(action.group().id(), action.onRow(), action.apart(), action.rare());
      }
    }
  }

  public record RepoView(@Nullable String project, @Nullable String reviewRequestUrl) {}
}
