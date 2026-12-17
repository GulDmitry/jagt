package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.task.TaskState;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Each role the brief names reads the round on its own, without the others' reasoning; the verdict
 * is then the code's: a question or an unreadable round goes to the human, any finding back to the
 * session, and ready only where every role found nothing and proved what it rested on.
 */
@Service
@RequiredArgsConstructor
public class MasterPanel {

  private final PanelReview reviewing;
  private final PanelPlan planning;
  private final RoundSources sources;

  /** True where the plan in front was read over the same inputs and its question asked. */
  public boolean planAsked(String taskId, TaskState task) {
    return StageStatuses.holdsPlan(task.standing().status())
        && sources.fingerprints().planAsked(taskId, task);
  }

  /** True while the review before the ship has not read the change or finding blocks await. */
  public boolean preShipPending(String taskId) {
    return sources.quotes().preShipPending(taskId);
  }

  /**
   * Writes the round's review file; false where the brief could not be read, and nothing was asked.
   */
  public boolean review(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    return reviewing.review(taskId, task, config);
  }

  /**
   * One read, not one per role: a plan answers a single question, whether it does what the ticket
   * asks.
   */
  public boolean plan(String taskId, TaskState task, ConfigFile.ArbiterConfig config) {
    return planning.plan(taskId, task, config);
  }
}
