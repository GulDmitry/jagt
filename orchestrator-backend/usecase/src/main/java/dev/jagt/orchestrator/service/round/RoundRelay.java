package dev.jagt.orchestrator.service.round;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.flow.session.SessionStanding;
import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.ThreadAuthors;
import dev.jagt.orchestrator.service.review.ReviewSweepService.SweepResult;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.RoundIds;
import dev.jagt.orchestrator.task.review.ReviewFacts;
import dev.jagt.orchestrator.task.turn.Step;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * A round with work for the agent, relayed unless it is the last one again, the agent's question
 * stands, the task stands stopped, or no case sends one of its steps at the task's status.
 */
@Service
@RequiredArgsConstructor
public class RoundRelay {

  private final StopDoors doors;
  private final StepDoors steps;
  private final CaseDoor door;
  private final SessionBrief sessionBrief;
  private final ThreadAuthors authors;

  public SweepResult relay(
      String taskId,
      RoundSource source,
      String mrUrl,
      ReviewFacts round,
      RoundIds ids,
      String said) {
    ReviewFacts r = doors.rounds().asking(taskId) ? round.withoutChecks() : round;
    SessionStanding standing = steps.standing().standing(taskId);
    String told = RoundRecord.orUnknown(r.pipeline().status());
    String read = "sweep " + taskId + ": " + r.discussion().threads().size() + " thread(s)";
    CaseDoor.Admission walked = walk(taskId, RoundBrief.steps(r, told));
    if (!walked.admitted()) {
      return new SweepResult(
          SweepResult.Kind.REFUSED,
          read
              + ", checks "
              + said
              + " — no case sends this round at the task's status, so nothing was relayed; see"
              + " misses.jsonl");
    }
    TaskStatus checked = walked.status();
    String brief =
        RoundBrief.named(
            RoundBrief.of(
                mrUrl,
                r,
                told,
                doors.rounds().sinceLast(taskId, ids),
                authors.lines(taskId, source, mrUrl, r.discussion().threads()),
                sessionBrief),
            doors.rounds().tag(ids));
    return switch (doors.rounds().round(taskId, r, ids, brief)) {
      case STOPPED -> stopped(read, said);
      case UNCHANGED -> unchanged(read, said);
      case ASKING -> asking(read, said);
      case RELAY -> {
        boolean relayed =
            steps
                .relay()
                .relayComposed(taskId, RoundBrief.steps(r, told), brief, checked, standing);
        yield relayed ? relayedResult(read, said) : afterRefusedRelay(taskId, read, said);
      }
    };
  }

  private CaseDoor.Admission walk(String taskId, List<Step> roundSteps) {
    CaseDoor.Admission last = new CaseDoor.Admission(true, null);
    for (Step step : roundSteps) {
      last = door.opens(taskId, step);
      if (!last.admitted()) {
        return last;
      }
    }
    return last;
  }

  private static SweepResult relayedResult(String read, String said) {
    return new SweepResult(SweepResult.Kind.RELAYED, read + " relayed, checks " + said);
  }

  private SweepResult afterRefusedRelay(String taskId, String read, String said) {
    return doors.stops().stopped(taskId) ? stopped(read, said) : unchanged(read, said);
  }

  private static SweepResult stopped(String read, String said) {
    return new SweepResult(
        SweepResult.Kind.STOPPED,
        read
            + ", checks "
            + said
            + " — jagt stopped this task, so nothing was relayed; `lift` it first");
  }

  private static SweepResult asking(String read, String said) {
    return new SweepResult(
        SweepResult.Kind.PENDING,
        read
            + ", checks "
            + said
            + " — the agent asked and waits for the human, so nothing was relayed");
  }

  private static SweepResult unchanged(String read, String said) {
    return new SweepResult(
        SweepResult.Kind.UNCHANGED,
        read
            + ", checks "
            + said
            + " — unchanged since the last round the agent answered, so it was left alone");
  }
}
