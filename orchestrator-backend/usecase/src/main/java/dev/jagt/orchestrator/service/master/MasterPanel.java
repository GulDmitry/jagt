package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.round.UnansweredFindings;
import dev.jagt.orchestrator.service.turn.TurnMarks;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Writing;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Each role the brief names reads the round on its own, without the others' reasoning; the verdict
 * is then the code's: a question or an unreadable round goes to the human, any finding back to the
 * session, and ready only where every role found nothing and proved what it rested on.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MasterPanel {

  private static final String UNWRITTEN = "plan-review-unwritten";
  private static final String LEFT_STEP = "plan review unwritten";

  private final PanelReview reviewing;
  private final PanelPlan planning;
  private final RoundSources sources;
  private final TurnMarks marks;
  private final UnansweredFindings findings;

  /** True where the plan in front was read over the same inputs and its question asked. */
  public boolean planAsked(String taskId, TaskState task) {
    return StageStatuses.holdsPlan(task.standing().status())
        && (leftUnwritten(task) || sources.fingerprints().planAsked(taskId, task));
  }

  /** True while the review before the ship has not read the change or finding blocks await. */
  public boolean preShipPending(String taskId) {
    return findings.awaiting(taskId).isPresent();
  }

  /**
   * Writes the round's review file; unwritten where the brief could not be read, and nothing was
   * asked.
   */
  public Writing review(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    return reviewing.review(taskId, task, config);
  }

  /**
   * One read, not one per role: a plan answers a single question, whether it does what the ticket
   * asks. A plan whose worktree is gone is neither retried nor left to the human.
   */
  public Writing plan(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    Writing written = planning.plan(taskId, task, config);
    if (written instanceof Writing.Unwritten) {
      unwritten(taskId, task);
    }
    return written;
  }

  private void unwritten(String taskId, TaskState task) {
    String turn = String.valueOf(task.work().turnOrNone().id());
    boolean retried = turn.equals(task.work().turnOrNone().mark(UNWRITTEN));
    log.atWarn()
        .setMessage("master review unwritten")
        .addKeyValue("task", taskId)
        .addKeyValue("alias", task.ticket().alias())
        .addKeyValue("cause", "the plan review wrote no verdict")
        .addKeyValue("effect", retried ? "the plan waits for the human" : "asked once more")
        .log();
    if (retried) {
      marks.left(taskId, LEFT_STEP);
    } else {
      marks.mark(taskId, UNWRITTEN, turn);
    }
  }

  private static boolean leftUnwritten(TaskState task) {
    return LEFT_STEP.equals(task.work().arbiterOrNone().left())
        && String.valueOf(task.work().turnOrNone().id())
            .equals(task.work().turnOrNone().mark(UNWRITTEN));
  }
}
