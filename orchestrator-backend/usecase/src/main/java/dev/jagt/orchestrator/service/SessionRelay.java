package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.usage.ModelTier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What a task's agent is told when its instructions change, and on which session. */
@Service
@RequiredArgsConstructor
public class SessionRelay {

  private final StateService stateService;
  private final FreshStarts freshStarts;
  private final RelayDelivery delivery;
  private final ContextAdditions additions;

  private TaskState requireTask(String taskId) {
    return stateService.task(taskId).orElseThrow(() -> Refusal.noSuchTask(taskId));
  }

  public String writeTaskContext(String taskId, String instructions) {
    return relay(taskId, instructions, FreshReason.IDLE_PAST_CACHE);
  }

  /**
   * Work on a round already handed back needs the notes and the brief, not the conversation that
   * wrote them.
   */
  public String relayFresh(String taskId, String instructions) {
    return relay(taskId, instructions, FreshReason.ROUND_HANDED_BACK);
  }

  /**
   * Keeps what the context file holds above its last addition, so an instruction still pending is
   * not lost.
   */
  public String relayUnder(String taskId, String addition) {
    return under(taskId, addition, FreshReason.IDLE_PAST_CACHE);
  }

  /** The same, on a fresh session: the round was already handed back. */
  public String relayUnderFresh(String taskId, String addition) {
    return under(taskId, addition, FreshReason.ROUND_HANDED_BACK);
  }

  /**
   * The human's own prompt to a session past a threshold: a fresh session starts at once. False,
   * with nothing written, where an open question of the old session would be lost.
   */
  public boolean relayUnderCold(String taskId, String addition, FreshReason reason) {
    String id = stateService.canonicalTaskId(taskId);
    TaskState task = requireTask(id);
    if (freshStarts.questionOpen(id)) {
      return false;
    }
    additions.write(id, task, addition);
    return freshStarts.startFresh(id, task, reason.cause(), null);
  }

  String under(String taskId, String addition, FreshReason reason) {
    String id = stateService.canonicalTaskId(taskId);
    TaskState task = requireTask(id);
    additions.write(id, task, addition);
    return delivery.reach(id, task, reason);
  }

  private String relay(String rawTaskId, String instructions, FreshReason reason) {
    String taskId = stateService.canonicalTaskId(rawTaskId);
    return delivery.relay(taskId, requireTask(taskId), instructions, reason);
  }

  /**
   * The stop is lifted already and the task's tier raised: start the session again on the tier it
   * names, the work carried over.
   */
  public String restartOnTier(String rawTaskId) {
    String taskId = stateService.canonicalTaskId(rawTaskId);
    TaskState task = requireTask(taskId);
    ModelTier tier = task.work().tier();
    if (tier == null) {
      throw Refusal.byState("Task " + taskId + " has no model tier to start on");
    }
    freshStarts.startFresh(taskId, task, "escalated to a higher model tier", tier);
    return "session of " + taskId + " started again on " + tier.current();
  }
}
