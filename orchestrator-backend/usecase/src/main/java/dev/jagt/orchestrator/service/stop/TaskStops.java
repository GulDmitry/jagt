package dev.jagt.orchestrator.service.stop;

import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.ReviewSweepService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.review.LoopBreaker;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.stop.StopTriage;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * The usecase door to a task's stop: tripped by the loop breaker or a miss, announced once, cleared
 * by a lift or by the read its trigger names.
 */
@Service
@RequiredArgsConstructor
public class TaskStops {

  /**
   * The refusals of a read that show the checks a stop waited on are gone; any other refusal says
   * nothing about them.
   */
  private static final Set<ReviewSweepService.SweepResult.Kind> DISPROVING_KINDS =
      EnumSet.of(
          ReviewSweepService.SweepResult.Kind.GONE, ReviewSweepService.SweepResult.Kind.NO_MR);

  public static final int MAX_EVIDENCE = 4_000;
  private static final String CUT = "\n[cut]";

  private final StopPolicy policy;
  private final StateService stateService;
  private final Clock clock;
  private final FlowRules rules;

  /** The stop standing once this one was set: an earlier stop stands, and keeps its own words. */
  public Optional<TaskStop> stop(String taskId, TaskStop.Trigger trigger, String evidence) {
    return trip(
        taskId,
        task -> task,
        _ -> Optional.of(new TaskStop(trigger, clock.millis(), bounded(evidence))));
  }

  private static String bounded(String evidence) {
    return evidence.length() <= MAX_EVIDENCE ? evidence : evidence.substring(0, MAX_EVIDENCE) + CUT;
  }

  /** A pause the human ordered in words, held to the same offer as their press. */
  public String pauseOnWord(String taskIdOrAlias, String reason) {
    String taskId = stateService.canonicalTaskId(taskIdOrAlias);
    TaskState task = stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskIdOrAlias));
    if (!rules.allows(task.standing().status(), TaskAction.PAUSE, Facts.projected(task))) {
      throw new Refusal(
          Refusal.Code.NOT_AVAILABLE,
          "pause is not available for " + taskId + " (it is " + task.standing().status() + ")");
    }
    stop(taskId, TaskStop.Trigger.PAUSE, reason);
    return "pause " + taskId + ": nothing of jagt moves it until the human lifts the stop";
  }

  /**
   * False where a round of {@code step}, a move too, would run past a ceiling, which stops the
   * task, or a stop stands.
   */
  public boolean roundDue(String taskId, String step) {
    LoopBreaker breaker = policy.breakers().current();
    return trip(
            taskId,
            task -> task,
            task ->
                breaker
                    .beforeRound(
                        step, task.work().turnOrNone(), task.round().trailOrNone(), clock.millis())
                    .or(() ->
                        breaker.beforeMove(
                            task.standing().history(), task.round().trailOrNone(), clock.millis())))
        .isEmpty();
  }

  /**
   * False where one more unattended move would run past the hour's ceiling, which stops the task,
   * or a stop stands.
   */
  public boolean moveDue(String taskId) {
    LoopBreaker breaker = policy.breakers().current();
    return trip(
            taskId,
            task -> task,
            task ->
                breaker.beforeMove(
                    task.standing().history(), task.round().trailOrNone(), clock.millis()))
        .isEmpty();
  }

  /**
   * The name a report gives the round it answers; blank where a fact the round turns on is unknown,
   * which no report can then name.
   */
  public String tag(ReviewFacts facts, String tip) {
    String key = factKey(facts, failing(facts), facts.noteFingerprint(), tip);
    return key.isEmpty() ? "" : new Untaken(Turn.digestOf(key), List.of(), "").tag();
  }

  /**
   * A round identical to the last one the session answered, bringing no new note on green checks,
   * or met by a standing question, is not news; one the session never named is relayed again.
   */
  public Relay round(String taskId, ReviewFacts facts, String brief, String tip) {
    String notes = facts.noteFingerprint();
    String failing = failing(facts);
    String key = factKey(facts, failing, notes, tip);
    String digest = Turn.digestOf(key.isEmpty() ? brief : key);
    Untaken untaken = key.isEmpty() ? null : new Untaken(digest, facts.noteKey().facts(), brief);
    AtomicReference<Relay> verdict = new AtomicReference<>(Relay.RELAY);
    LoopBreaker breaker = policy.breakers().current();
    Optional<TaskStop> stop =
        trip(
            taskId,
            task -> {
              verdict.set(verdictOn(task, digest, notes, failing));
              return verdict.get() == Relay.RELAY
                  ? task.withTrail(grown(task, facts, failing, digest, notes)).withUntaken(untaken)
                  : task;
            },
            task ->
                verdict.get() == Relay.RELAY
                    ? breaker.afterRound(
                        task.round().trailOrNone(), task.standing().history(), clock.millis())
                    : Optional.empty());
    return stop.isPresent() ? Relay.STOPPED : verdict.get();
  }

  private RoundTrail grown(
      TaskState task, ReviewFacts facts, String failing, String digest, String notes) {
    RoundTrail trail = task.round().trailOrNone();
    boolean again = task.round().untaken() != null && trail.relayed(digest);
    return again
        ? trail
        : trail.withRound(
            new RoundTrail.Round(
                clock.millis(), facts.discussion().threads().size(), failing, digest, notes));
  }

  private static Relay verdictOn(TaskState task, String digest, String notes, String failing) {
    RoundTrail trail = task.round().answeredTrail();
    if (task.standing().report().asks() && !trail.newNotes(notes)) {
      return Relay.ASKING;
    }
    if (trail.divertedToPlan(task.standing().history())) {
      return Relay.RELAY;
    }
    return trail.relayed(digest) || trail.noNewNote(notes, failing) ? Relay.UNCHANGED : Relay.RELAY;
  }

  /**
   * Whether the agent's own question stands, which holds the checks back and nothing of the
   * threads.
   */
  public boolean asking(String taskId) {
    return stateService.task(taskId).filter(task -> task.standing().report().asks()).isPresent();
  }

  /** The round's threads told against the last round relayed into the task. */
  public String sinceLast(String taskId, ReviewFacts facts) {
    return stateService
        .task(taskId)
        .map(task -> task.round().answeredTrail().sinceLast(facts))
        .orElse("");
  }

  public boolean mayShip(String taskId) {
    LoopBreaker breaker = policy.breakers().current();
    return trip(
            taskId,
            task -> task,
            task ->
                breaker.beforeShip(
                    task.round().trailOrNone(), task.standing().history(), clock.millis()))
        .isEmpty();
  }

  /** Writes the read onto the standing stop only while that stop is the one it was made for. */
  public void triaged(String taskId, String stopKey, StopTriage read) {
    stateService.reduce(taskId, (reducer, task) -> reducer.triaged(task, stopKey, read));
  }

  public boolean stopped(String taskId) {
    return stateService.task(taskId).filter(taskState -> taskState.work().stopped()).isPresent();
  }

  /** Whether the human keeps this verb from the Master, whatever phase the task stands in. */
  public boolean arbiterKeeps(String taskId, TaskAction action) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .filter(task -> policy.profiles().at(task).keeps(action, task))
        .isPresent();
  }

  /** Whether the Master spent the lifts it holds between two of the human's. */
  public boolean arbiterLiftsSpent(String taskId) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .filter(task -> task.work().arbiterOrNone().liftedStops() >= StopHold.LIFTS_PER_HUMAN)
        .isPresent();
  }

  /**
   * A human's lift, or a deploy's, restores the Master's lifts; the Master's own lift spends one.
   */
  public void lift(String taskId) {
    boolean byTheArbiter = CaseDoor.byTheArbiter();
    stateService.reduce(
        taskId,
        (reducer, task) ->
            reducer.arbiterLiftedStops(
                reducer.lift(task, clock.millis()),
                byTheArbiter ? task.work().arbiterOrNone().liftedStops() + 1 : 0));
  }

  /**
   * The {@code lift} verb: a repeated failure's lift leaves the session due on the next model tier;
   * true then.
   */
  public boolean liftPressed(String taskId) {
    boolean byTheArbiter = CaseDoor.byTheArbiter();
    boolean nextTier = stateService.task(taskId).filter(Facts::liftsOnNextTier).isPresent();
    stateService.reduce(
        taskId,
        (reducer, task) ->
            reducer.arbiterLiftedStops(
                reducer.untold(
                    nextTier
                        ? reducer.escalated(task, clock.millis())
                        : reducer.lift(task, clock.millis()),
                    ToldOnce.Kind.VERIFY_FAILED),
                byTheArbiter ? task.work().arbiterOrNone().liftedStops() + 1 : 0));
    return nextTier;
  }

  /** A deploy by a human restores the Master's lifts, whether or not a stop stands. */
  public void restoreArbiterLifts(String taskId) {
    stateService.reduce(taskId, (reducer, task) -> reducer.arbiterLiftedStops(task, 0));
  }

  /**
   * The stop a read of the checks ended: one whose trigger ends on a read, and the read listed the
   * checks, not red.
   */
  public Optional<TaskStop> endOnRead(String taskId, Pipeline read) {
    return endWhen(
        taskId,
        TaskStop.Trigger.Ends.HOST_READ,
        read != Pipeline.UNKNOWN && read != Pipeline.RED,
        "");
  }

  /** The stop a read listing every deploy pipeline ended: one whose trigger ends on it. */
  public Optional<TaskStop> endOnDeployRead(String taskId) {
    return endWhen(taskId, TaskStop.Trigger.Ends.DEPLOY_READ, true, "");
  }

  /** The stop a read of every input an acceptance round is given ended. */
  public Optional<TaskStop> endOnInputRead(String taskId) {
    return endWhen(taskId, TaskStop.Trigger.Ends.INPUT_READ, true, "");
  }

  /** The stop that ended because the session's window runs again: one whose trigger ends on it. */
  public Optional<TaskStop> endOnSessionAlive(String taskId) {
    return endWhen(taskId, TaskStop.Trigger.Ends.SESSION_ALIVE, true, "");
  }

  /** The stop a session's report that is no wait ended: one whose trigger ends on it. */
  public Optional<TaskStop> endOnReport(String taskId) {
    return endWhen(taskId, TaskStop.Trigger.Ends.SESSION_REPORT, true, "");
  }

  /** Whether a stop of {@code trigger} stands on the task. */
  public boolean standing(String taskId, TaskStop.Trigger trigger) {
    return stateService
        .task(taskId)
        .map(taskState -> taskState.work().stop())
        .filter(stop -> stop.trigger() == trigger)
        .isPresent();
  }

  /**
   * The stop a refused read ended: one whose trigger ends on a read, and the refusal says the
   * checks are no more on a request the stop was counted on; {@code request} is blank where the
   * refusal is about none.
   */
  public Optional<TaskStop> endOnRefusal(
      String taskId, ReviewSweepService.SweepResult.Kind refusal, String request) {
    return endWhen(
        taskId, TaskStop.Trigger.Ends.HOST_READ, DISPROVING_KINDS.contains(refusal), request);
  }

  private Optional<TaskStop> endWhen(
      String taskId, TaskStop.Trigger.Ends ends, boolean disproves, String request) {
    AtomicReference<@Nullable TaskStop> ended = new AtomicReference<>();
    stateService.reduce(
        taskId,
        (reducer, task) -> {
          TaskState after = disproves ? reducer.ended(task, ends, request, clock.millis()) : task;
          if (task.work().stopped() && !after.work().stopped()) {
            ended.set(task.work().stop());
          }
          return after;
        });
    return Optional.ofNullable(ended.get());
  }

  /** The stop standing once {@code check} read the task. */
  public Optional<TaskStop> trip(String taskId, Function<TaskState, Optional<TaskStop>> check) {
    return trip(taskId, task -> task, check);
  }

  /** The stop standing once {@code record} ran and {@code check} read what it recorded. */
  private Optional<TaskStop> trip(
      String taskId,
      UnaryOperator<TaskState> record,
      Function<TaskState, Optional<TaskStop>> check) {
    AtomicReference<@Nullable TaskStop> standing = new AtomicReference<>();
    AtomicReference<@Nullable TaskStop> tripped = new AtomicReference<>();
    AtomicReference<@Nullable TaskState> stoppedTask = new AtomicReference<>();
    stateService.reduce(
        taskId,
        (reducer, task) -> tripOn(reducer, task, record, check, standing, tripped, stoppedTask));
    Optional.ofNullable(tripped.get())
        .ifPresent(stop ->
            policy
                .announcements()
                .announce(taskId, Objects.requireNonNull(stoppedTask.get()), stop));
    return Optional.ofNullable(standing.get());
  }

  private TaskState tripOn(
      TaskReducer reducer,
      TaskState task,
      UnaryOperator<TaskState> record,
      Function<TaskState, Optional<TaskStop>> check,
      AtomicReference<@Nullable TaskStop> standing,
      AtomicReference<@Nullable TaskStop> tripped,
      AtomicReference<@Nullable TaskState> stoppedTask) {
    if (task.work().stopped()) {
      standing.set(task.work().stop());
      return task;
    }
    TaskState recorded = record.apply(task);
    Optional<TaskStop> stop = check.apply(recorded);
    TaskState after = stop.map(s -> reducer.stop(recorded, s, clock.millis())).orElse(recorded);
    stop.ifPresent(tripped::set);
    stop.ifPresent(_ -> stoppedTask.set(after));
    stop.ifPresent(standing::set);
    return after;
  }

  /**
   * Equal for one round read twice, the brief's wording aside; empty where a fact it turns on is
   * unknown.
   */
  private static String factKey(ReviewFacts facts, String failing, String notes, String tip) {
    boolean red = Pipeline.of(facts.pipeline().status()) == Pipeline.RED;
    boolean redUnattributed = red && (failing.isBlank() || tip.isBlank());
    boolean unnoted = !facts.discussion().threads().isEmpty() && notes.isBlank();
    boolean unknown =
        redUnattributed || unnoted || (!red && facts.discussion().threads().isEmpty());
    return unknown ? "" : (red ? failing + "@" + tip : "") + "\n" + notes;
  }

  private static String failing(ReviewFacts facts) {
    return Pipeline.of(facts.pipeline().status()) == Pipeline.RED
        ? facts.pipeline().failure().lines().findFirst().orElse("")
        : "";
  }

  public enum Relay {
    RELAY,
    UNCHANGED,
    ASKING,
    STOPPED
  }
}
