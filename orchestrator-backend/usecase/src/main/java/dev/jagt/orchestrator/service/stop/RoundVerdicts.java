package dev.jagt.orchestrator.service.stop;

import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.LoopBreaker;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.review.RoundKey;
import dev.jagt.orchestrator.task.review.RoundTrail;
import dev.jagt.orchestrator.task.review.Untaken;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * What a review round brings the session: its name, and whether it is relayed, repeated or stopped.
 */
@Service
@RequiredArgsConstructor
public class RoundVerdicts {

  private final TaskStops stops;
  private final StopPolicy policy;
  private final StateService stateService;
  private final Clock clock;

  /**
   * The name a report gives the round it answers; blank where a fact the round turns on is unknown,
   * which no report can then name.
   */
  public String tag(RoundIds ids) {
    RoundKey key = RoundKey.of(ids);
    return key.known() ? new Untaken(Turn.digestOf(key.stored()), List.of(), "").tag() : "";
  }

  /**
   * A round identical to the last one the session answered, bringing no new note on green checks,
   * or met by a standing question, is not news; one the session never named is relayed again.
   */
  public Relay round(String taskId, ReviewFacts facts, RoundIds ids, String brief) {
    RoundKey key = RoundKey.of(ids);
    String digest = Turn.digestOf(key.stored());
    Untaken untaken = key.known() ? Untaken.of(digest, key, brief) : null;
    AtomicReference<Relay> verdict = new AtomicReference<>(Relay.RELAY);
    LoopBreaker breaker = policy.breakers().current();
    Optional<TaskStop> stop =
        stops.trip(
            taskId,
            task -> {
              verdict.set(verdictOn(task, digest, key));
              return verdict.get() == Relay.RELAY
                  ? task.withRound(r -> r.withTrail(grown(task, facts, digest, key)))
                      .withRound(r -> r.withUntaken(untaken))
                  : task;
            },
            task ->
                verdict.get() == Relay.RELAY
                    ? breaker.afterRound(
                        task.round().trailOrNone(), task.standing().history(), clock.millis())
                    : Optional.empty());
    return stop.isPresent() ? Relay.STOPPED : verdict.get();
  }

  private RoundTrail grown(TaskState task, ReviewFacts facts, String digest, RoundKey key) {
    RoundTrail trail = task.round().trailOrNone();
    boolean again = task.round().untaken() != null && trail.relayed(digest);
    return again
        ? trail
        : trail.withRound(
            new RoundTrail.Round(clock.millis(), facts.discussion().threads().size(), digest, key));
  }

  private static Relay verdictOn(TaskState task, String digest, RoundKey key) {
    RoundTrail trail = task.round().answeredTrail();
    if (task.standing().report().asks() && !trail.newNotes(key)) {
      return Relay.ASKING;
    }
    if (trail.divertedToPlan(task.standing().history())) {
      return Relay.RELAY;
    }
    return key.known() && (trail.relayed(digest) || trail.noNewNote(key))
        ? Relay.UNCHANGED
        : Relay.RELAY;
  }

  /**
   * Whether the agent's own question stands, which holds the checks back and nothing of the
   * threads.
   */
  public boolean asking(String taskId) {
    return stateService.task(taskId).filter(task -> task.standing().report().asks()).isPresent();
  }

  /** The round's threads told against the last round relayed into the task. */
  public String sinceLast(String taskId, RoundIds ids) {
    return stateService
        .task(taskId)
        .map(task -> task.round().answeredTrail().sinceLast(RoundKey.of(ids)))
        .orElse("");
  }

  public enum Relay {
    RELAY,
    UNCHANGED,
    ASKING,
    STOPPED
  }
}
