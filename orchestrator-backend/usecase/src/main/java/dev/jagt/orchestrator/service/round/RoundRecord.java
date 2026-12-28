package dev.jagt.orchestrator.service.round;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.HostMoves;
import dev.jagt.orchestrator.flow.TaskReducer;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.PushedTips;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Checks;
import dev.jagt.orchestrator.task.deploy.ChecksUnread;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Keeps what the host said about a round: a later poll saying the same thing writes nothing, or an
 * unattended sweep would rewrite the state on a loop. ONE write, every fact coming off one read. A
 * round that could not read them leaves the older round's word standing, flagged.
 */
@Service
@RequiredArgsConstructor
public class RoundRecord {

  private final StateService stateService;
  private final Clock clock;
  private final RedCauses causes;

  public Recorded record(RoundReading.Round round) {
    String taskId = round.task().taskId();
    ReviewFacts facts = round.facts();
    Generation readAt = round.readAt();
    if (movedPast(taskId, readAt)) {
      return new Recorded(RedCauses.Verdict.CODE, true);
    }
    if (gotNoListing(facts.pipeline().status())) {
      long now = clock.millis();
      stateService.reduce(
          taskId, (reducer, task) -> observedRed(reducer, task, readAt, facts, round.tip(), now));
      return new Recorded(RedCauses.Verdict.CODE, false);
    }
    recordListed(taskId, facts, round.tip(), readAt, () -> causes.failing(round));
    return new Recorded(causes.judge(round, Pipeline.of(round.said())), false);
  }

  private TaskState observedRed(
      TaskReducer reducer,
      TaskState task,
      Generation readAt,
      ReviewFacts facts,
      String tip,
      long now) {
    HostMoves hosts = reducer.hosts();
    return reducer
        .turns()
        .observed(
            task,
            readAt,
            current ->
                hosts.headSeen(
                    hosts
                        .approvalRead(
                            hosts.checksUnread(
                                current, new ChecksUnread(now, facts.pipeline().failure())),
                            facts.request().approved())
                        .withRound(r -> r.withRequestOpenedAt(facts.request().openedAt())),
                    new PushedTips(tip)));
  }

  private boolean movedPast(String taskId, Generation readAt) {
    Optional<TaskState> task = stateService.task(taskId);
    if (task.isEmpty()) {
      return false;
    }
    AtomicBoolean fresh = new AtomicBoolean();
    stateService
        .reducer()
        .turns()
        .observed(
            task.get(),
            readAt,
            landing -> {
              fresh.set(true);
              return landing;
            });
    return !fresh.get();
  }

  /**
   * Writes what a read that listed the checks said on {@code tip} and nothing else; a read that
   * listed none writes nothing.
   */
  public void recordListed(String taskId, ReviewFacts facts, String tip, Generation readAt) {
    recordListed(taskId, facts, tip, readAt, List::of);
  }

  private void recordListed(
      String taskId,
      ReviewFacts facts,
      String tip,
      Generation readAt,
      Supplier<List<JobName>> failing) {
    if (gotNoListing(facts.pipeline().status())) {
      return;
    }
    Optional<TaskState> before = stateService.task(taskId);
    String read = Pipeline.of(orUnknown(facts.pipeline().status())).said();
    int unresolved =
        facts.discussion().threads().size() + facts.discussion().awaitingReviewer().size();
    if (checksChanged(before, facts, tip, read) || requestFactsChanged(before, facts, unresolved)) {
      List<JobName> failed = Pipeline.of(read) == Pipeline.RED ? failing.get() : List.of();
      stateService.reduce(
          taskId,
          (reducer, task) ->
              observedListed(
                  reducer, task, readAt, facts, tip, new Listed(read, failed, unresolved)));
    }
  }

  private static boolean checksChanged(
      Optional<TaskState> before, ReviewFacts facts, String tip, String read) {
    Optional<Checks> beforeChecks = before.map(TaskState::checks);
    boolean newChecks =
        !Objects.equals(beforeChecks.map(Checks::pipelineStatus).orElse(null), read)
            || beforeChecks.map(Checks::unread).orElse(false);
    boolean newTip =
        !tip.isBlank() && !tip.equals(beforeChecks.map(Checks::checksTip).orElse(null));
    boolean newApproval =
        !Objects.equals(
            before.map(taskState -> taskState.round().approved()).orElse(null),
            facts.request().approved());
    return newChecks || newTip || newApproval;
  }

  private static boolean requestFactsChanged(
      Optional<TaskState> before, ReviewFacts facts, int unresolved) {
    Optional<Checks> beforeChecks = before.map(TaskState::checks);
    boolean newOpened =
        facts.request().openedAt() > 0
            && before.map(taskState -> taskState.round().requestOpenedAt()).orElse(0L)
                != facts.request().openedAt();
    boolean newThreads =
        !Objects.equals(beforeChecks.map(Checks::unresolvedThreads).orElse(null), unresolved);
    boolean newUrl =
        !facts.pipeline().url().isBlank()
            && !facts.pipeline().url().equals(beforeChecks.map(Checks::pipelineUrl).orElse(null));
    return newOpened || newUrl || newThreads;
  }

  private TaskState observedListed(
      TaskReducer reducer,
      TaskState task,
      Generation readAt,
      ReviewFacts facts,
      String tip,
      Listed listed) {
    HostMoves hosts = reducer.hosts();
    PushedTips pushed = new PushedTips(tip);
    Pipeline verdict = Pipeline.of(listed.read());
    return reducer
        .turns()
        .observed(
            task,
            readAt,
            current ->
                hosts
                    .threadsRead(
                        hosts.approvalRead(
                            hosts.checksRead(
                                hosts.headSeen(current, pushed), verdict, pushed, listed.failing()),
                            facts.request().approved()),
                        listed.unresolved())
                    .withRound(r -> r.withRequestOpenedAt(facts.request().openedAt()))
                    .withChecks(c -> c.withPipelineUrl(facts.pipeline().url())));
  }

  /**
   * Whether the round got no listing at all — the one word the reader writes for that. NOT the
   * verdict: {@code Pipeline.UNKNOWN} also covers a word the parser does not recognise, which IS a
   * read.
   */
  private static boolean gotNoListing(String read) {
    return read == null || read.isBlank() || "unknown".equalsIgnoreCase(read.strip());
  }

  /**
   * A round that answered nothing still has to say so in a word, or every line quoting it renders a
   * hole.
   */
  static String orUnknown(String read) {
    return read == null || read.isBlank() ? "unknown" : read;
  }

  private record Listed(String read, List<JobName> failing, int unresolved) {}

  /**
   * {@code red} whose fault a red run is; {@code stale} that the task moved past the read, which
   * then moves nothing.
   */
  public record Recorded(RedCauses.Verdict red, boolean stale) {}
}
