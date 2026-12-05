package dev.jagt.orchestrator.service.turn;

import dev.jagt.orchestrator.flow.Checkers;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.Turns;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.flow.session.StopHold;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Optional;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * A task's turn, written into the task so a restart keeps it; whoever it passes to is {@link
 * Turns#next}'s answer.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TaskTurns {

  /** The tree, as {@code WorktreeChanges#state} reads it, on which the Master pressed ship. */
  public static final String PRESSED_SHIP = "press:ship";

  private final StateService stateService;
  private final Clock clock;
  private final Checkers checkers;

  public Turn.Holder next(TaskState task, Arbiter.Profile profile, Facts.Reach reach) {
    return Turns.next(
        task.standing().status(),
        task.standing().report(),
        task.work().stopped() ? StopHold.HUMAN : StopHold.NONE,
        checkers.of(task),
        profile,
        Facts.projected(task).withReach(reach));
  }

  public Turn of(String taskId) {
    return stateService
        .task(stateService.canonicalTaskId(taskId))
        .map(taskState -> taskState.work().turnOrNone())
        .orElse(Turn.none());
  }

  public Optional<SessionStanding> standing(String taskId) {
    return stateService.task(stateService.canonicalTaskId(taskId)).map(SessionStanding::of);
  }

  public void opened(String taskId, String step, String digest, @Nullable TaskStatus checked) {
    stateService.updateTask(stateService.canonicalTaskId(taskId), opening(step, digest));
    if (checked != null) {
      mark(taskId, Turn.sentKey(step), checked.name());
    }
    announced(taskId, step, checked);
  }

  /**
   * Puts {@code before} back where the turn is still the {@code opened} one; a turn moved on since
   * stays.
   */
  public boolean restored(String taskId, Turn opened, Turn before) {
    boolean[] restored = new boolean[1];
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> {
          restored[0] = task.work().turnOrNone().sameTurnAs(opened);
          return restored[0] ? reducer.turnRestored(task, before) : task;
        });
    return restored[0];
  }

  /** The write that opens the session's turn, for a caller that makes it part of a larger one. */
  public UnaryOperator<TaskState> opening(String step, String digest) {
    return task ->
        stateService.reducer().relayed(task, step, digest, answeredBy(task), clock.millis());
  }

  private static String answeredBy(TaskState task) {
    return Turn.digestOf(
        task.standing().history().reversed().stream()
            .filter(move -> move.origin() == ActionOrigin.MCP)
            .findFirst()
            .map(move -> move.status() + "\n" + (move.why() == null ? "" : move.why()))
            .orElse(""));
  }

  /**
   * {@code checked} is the status the door admitted the step at, not the one the task holds by now.
   */
  public void announced(String taskId, String step, @Nullable TaskStatus checked) {
    String id = stateService.canonicalTaskId(taskId);
    log.atInfo()
        .setMessage("turn opened")
        .addKeyValue("task", id)
        .addKeyValue("step", step)
        .addKeyValue("status", checked == null ? "unknown" : checked)
        .addKeyValue("turn", of(id).id())
        .log();
  }

  /**
   * The {@code role}'s read of {@code step} ended: its turn closes where it still stands, and a
   * turn opened since stays.
   */
  public void closed(String taskId, String role, String step, String digest) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) ->
            reducer.checkerReadEnded(
                task, role, step, digest, task.standing().lastActiveTimestamp()));
  }

  /** The turn the task's last report answered, passed to whoever holds it now. */
  public static TaskState closed(TaskReducer reducer, TaskState task) {
    return reducer.turnClosed(task, task.standing().lastActiveTimestamp());
  }

  /**
   * A reply refused stops its task first, and a stopped task's turn is the human's whatever the
   * Master's profile.
   */
  public void refused(String taskId) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId), (reducer, task) -> closed(reducer, task));
  }

  public void left(String taskId, String step) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId), (reducer, task) -> reducer.arbiterLeft(task, step));
  }

  public void took(String taskId) {
    stateService.reduce(stateService.canonicalTaskId(taskId), TaskReducer::arbiterTook);
  }

  public void unanswered(String taskId) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.arbiterUnanswered(task, task.standing().askedDigest()));
  }

  public void askedStop(String taskId, String key) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.arbiterAskedStop(task, key));
  }

  public void pressedDeploy(String taskId, String arrival) {
    stateService.reduce(
        stateService.canonicalTaskId(taskId),
        (reducer, task) -> reducer.arbiterPressedDeploy(task, arrival));
  }

  public void mark(String taskId, String step, String value) {
    stateService.updateTask(
        stateService.canonicalTaskId(taskId), task -> task.withMark(step, value));
  }

  /** The tree a ship was pressed on, kept on the ship's own step as a digest. */
  public void shippedOn(String taskId, String tree) {
    String digest = HexFormat.of().formatHex(sha256(tree));
    stateService.updateTask(
        stateService.canonicalTaskId(taskId), task -> task.withLastShipTree(digest));
  }

  private static byte[] sha256(String text) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 is part of every JVM, text: " + text.length(), e);
    }
  }

  public void unmark(String taskId, String step) {
    stateService.updateTask(stateService.canonicalTaskId(taskId), task -> task.withoutMark(step));
  }

  /** The question standing on the task, as the Master's {@code unanswered} mark records it. */
  public static String asked(TaskState task) {
    return task.standing().askedDigest();
  }
}
