package dev.jagt.orchestrator.service.turn;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.Turn;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

/**
 * A step's facts are jagt's and come first; what the session is asked to do with them is the
 * brief's. Every relay opens the session's turn. Each answers false where no case sends the step at
 * the task's status, or where the session still holds the turn this step opened with the same
 * facts, or where a lost reach of the code host holds the step. The turn is recorded before the
 * session is told, and put back where telling it fails. A step the brief leaves empty sends its
 * facts alone.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StepRelay {

  private final SessionBrief brief;
  private final StepChannels channels;
  private final CaseDoor door;
  private final TaskTurns turns;
  private final StepStanding standing;

  public boolean relay(
      String taskId, Step step, String facts, Delivery delivery, SessionStanding read) {
    standing.requireStanding(taskId, step.id(), read);
    if (standing.held(taskId, step)) {
      return false;
    }
    Optional<CaseDoor.Admission> admission = admitted(taskId, step, facts, delivery);
    admission.ifPresent(opened ->
        recorded(
            taskId,
            step.id(),
            Turn.digestOf(facts),
            opened.status(),
            () -> sender(taskId, delivery).accept(told(step, facts))));
    return admission.isPresent();
  }

  public boolean relay(String taskId, Step step, String facts, Delivery delivery, Claim claim) {
    standing.requireStanding(taskId, step, claim);
    if (standing.held(taskId, step)) {
      return false;
    }
    Optional<CaseDoor.Admission> admission = admitted(taskId, step, facts, delivery);
    if (admission.isEmpty()) {
      return false;
    }
    String digest = Turn.digestOf(facts);
    AtomicReference<Turn> opened = new AtomicReference<>();
    UnaryOperator<TaskState> opening = turns.opening(step.id(), digest);
    StandingClaims.Claimed claimed =
        claim
            .write()
            .apply(task -> {
              TaskState written = opening.apply(task);
              opened.set(written.work().turnOrNone());
              return written;
            });
    if (claimed == StandingClaims.Claimed.MOVED_ON) {
      throw standing.dropped(taskId, step.id(), claim);
    }
    if (claimed == StandingClaims.Claimed.GONE) {
      return false;
    }
    turns.announced(taskId, step.id(), admission.get().status());
    try {
      sender(taskId, delivery).accept(told(step, facts));
    } catch (PortFailure | Processes.Stopped failure) {
      standing.undone(taskId, step.id(), claim, opened.get(), failure);
      throw failure;
    }
    return true;
  }

  /** Written whatever the session already holds, as a hand-off that must land again. */
  public boolean write(String taskId, Step step, String facts, SessionStanding read) {
    return sent(taskId, step, facts, read, told -> channels.relay().writeTaskContext(taskId, told));
  }

  /** Typed into the session's window, which takes one line. */
  public boolean say(String taskId, Step step, String facts, SessionStanding read) {
    return sent(
        taskId,
        step,
        facts,
        read,
        told -> channels.lines().say(taskId, told.replaceAll("\\s*\\n\\s*", " ")));
  }

  /**
   * A round of text already holding its steps' sections, sent afresh, below the brief of a deploy
   * conflict still unmerged; every step has passed the door at {@code checked}.
   */
  public boolean relayComposed(
      String taskId,
      List<Step> steps,
      String text,
      @Nullable TaskStatus checked,
      SessionStanding read) {
    String step = Step.joined(steps);
    standing.requireStanding(taskId, step, read);
    if (steps.stream().anyMatch(held -> standing.held(taskId, held))) {
      return false;
    }
    String digest = Turn.digestOf(text);
    if (turns.of(taskId).holds(step, digest) || !door.roundDue(taskId, step)) {
      return false;
    }
    Runnable send =
        standing.conflicted(taskId)
            ? () -> channels.relay().relayUnderFresh(taskId, text)
            : () -> channels.relay().relayFresh(taskId, text);
    recorded(taskId, step, digest, checked, send);
    return true;
  }

  private boolean sent(
      String taskId, Step step, String facts, SessionStanding read, Consumer<String> send) {
    standing.requireStanding(taskId, step.id(), read);
    if (standing.held(taskId, step)) {
      return false;
    }
    CaseDoor.Admission admission = door.opens(taskId, step);
    if (!admission.admitted()) {
      return false;
    }
    recorded(
        taskId,
        step.id(),
        Turn.digestOf(facts),
        admission.status(),
        () -> send.accept(told(step, facts)));
    return true;
  }

  private Optional<CaseDoor.Admission> admitted(
      String taskId, Step step, String facts, Delivery delivery) {
    return Optional.of(door.opens(taskId, step))
        .filter(CaseDoor.Admission::admitted)
        .filter(_ -> !turns.of(taskId).holds(step.id(), Turn.digestOf(facts)))
        .filter(_ -> delivery != Delivery.ROUND || door.roundDue(taskId, step.id()));
  }

  private Consumer<String> sender(String taskId, Delivery delivery) {
    return switch (delivery) {
      case CONTEXT, ROUND -> told -> channels.relay().writeTaskContext(taskId, told);
      case UNDER -> told -> channels.relay().relayUnder(taskId, told);
      case UNDER_FRESH -> told -> channels.relay().relayUnderFresh(taskId, told);
    };
  }

  private void recorded(
      String taskId, String step, String digest, @Nullable TaskStatus checked, Runnable send) {
    Turn before = turns.of(taskId);
    turns.opened(taskId, step, digest, checked);
    Turn opened = turns.of(taskId);
    try {
      send.run();
    } catch (PortFailure | Processes.Stopped failure) {
      boolean restored = turns.restored(taskId, opened, before);
      log.atError()
          .setMessage("relay failed")
          .addKeyValue("task", taskId)
          .addKeyValue("step", step)
          .addKeyValue("cause", failure.toString())
          .addKeyValue(
              "effect", restored ? "the turn put back" : "the task had moved on, left as it is")
          .setCause(failure)
          .log();
      throw failure;
    }
  }

  private String told(Step step, String facts) {
    return brief
        .section(step)
        .filter(ask -> !ask.isBlank())
        .map(ask -> facts + "\n\n" + ask)
        .orElse(facts);
  }

  /**
   * The write that opens the turn together with what else must land with it, made while the task
   * still stands as {@code read}; the session is told after the write, outside any lock. {@code
   * undo} puts the task back, given the turn the write opened, and answers false where the task
   * moved on since.
   */
  public record Claim(
      SessionStanding read,
      Function<UnaryOperator<TaskState>, StandingClaims.Claimed> write,
      Predicate<Turn> undo) {}

  /** How the session is told; every delivery opens the turn. */
  public enum Delivery {
    /** Written to the task's context file. */
    CONTEXT,
    /**
     * A round sent back to work: written to the context file, false too where the rounds of this
     * step running reached their ceiling.
     */
    ROUND,
    /** Below an instruction still pending, which stands. */
    UNDER,
    /** Below an instruction still pending, on a fresh session. */
    UNDER_FRESH
  }
}
