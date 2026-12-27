package dev.jagt.orchestrator.service.round;

import dev.jagt.orchestrator.flow.ReportLandings;
import dev.jagt.orchestrator.flow.StatusSets;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.RedCauses;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * What one round read means: its facts recorded for the tick to land, and the sweep's answer or the
 * brief relayed to the agent.
 */
@Service
@RequiredArgsConstructor
public class RoundOutcome {

  private final RoundRecord roundRecord;
  private final RoundRelay relay;
  private final ConfigService config;

  public SweepResult settle(RoundReading.Round round) {
    // THIS round's own read is what decides and what is relayed; the word the CARD carries is the
    // last one a round managed to read, and a green nobody looked at must not mark the task
    // REVIEWED.
    String taskId = round.task().taskId();
    String said = round.said();
    ReviewFacts r = round.facts();
    RoundRecord.Recorded recorded = roundRecord.record(round);
    if (recorded.stale()) {
      return new SweepResult(
          SweepResult.Kind.UNCHANGED,
          "sweep " + taskId + ": read taken before the task moved on — read again next tick");
    }
    RedCauses.Verdict red = recorded.red();
    Optional<TaskStatus> read =
        ReportLandings.readReview(
            !r.discussion().threads().isEmpty() || !r.discussion().awaitingReviewer().isEmpty(),
            r.request().approved(),
            Pipeline.of(said),
            red.cause(),
            red.retryLeft());
    if (read.filter(StatusSets::approved).isPresent()) {
      return new SweepResult(
          SweepResult.Kind.APPROVED,
          "sweep " + taskId + ": approved, checks " + said + " — `deploy` or `done`");
    }
    if (read.filter(StatusSets::reviewed).isPresent()) {
      return new SweepResult(
          SweepResult.Kind.REVIEWED,
          "sweep "
              + taskId
              + ": checks "
              + said
              + ", nothing unresolved"
              + (round.tip().isBlank() ? ", pushed tip unread" : "")
              + " — "
              + (config.load().deploy().requireApprovalOrDefault()
                  ? "waiting for an approval; `deploy` without one"
                  : "reviewed; `deploy` or `done`"));
    }
    return open(round, red.retryLeft() ? r.withoutChecks() : r, read.isEmpty(), red.waiting());
  }

  private SweepResult open(RoundReading.Round round, ReviewFacts r, boolean held, String waiting) {
    String taskId = round.task().taskId();
    String said = round.said();
    if (held
        && r.discussion().threads().isEmpty()
        && !r.discussion().awaitingReviewer().isEmpty()) {
      return new SweepResult(
          SweepResult.Kind.PENDING,
          "sweep "
              + taskId
              + ": checks "
              + said
              + ", "
              + r.discussion().awaitingReviewer().size()
              + " thread(s) answered by the agent — waiting on the reviewer");
    }
    if (held && r.discussion().threads().isEmpty()) {
      return new SweepResult(
          SweepResult.Kind.PENDING,
          "sweep "
              + taskId
              + ": checks "
              + said
              + (waiting.isBlank()
                  ? ", nothing unresolved yet, not approved — waiting"
                  : " on infrastructure, nothing unresolved — retry armed (" + waiting + ")"));
    }
    return relay.relay(taskId, RoundSource.REQUEST, round.mrUrl(), r, round.ids(), said);
  }
}
