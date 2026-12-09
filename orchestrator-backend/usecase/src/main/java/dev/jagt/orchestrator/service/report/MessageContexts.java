package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.Artifact;
import dev.jagt.orchestrator.task.plan.PlanGate;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What the rules may ask about the task a message is about. */
@Component
@RequiredArgsConstructor
public class MessageContexts {

  private final StateService stateService;
  private final ConfigService configService;

  public MessageContext contextFor(String taskId) {
    return new MessageContext(
        known(taskId),
        stateService
            .task(taskId)
            .filter(task -> task.gate().planGate() == PlanGate.REQUIRED)
            .isPresent(),
        List.copyOf(configService.load().projects().keySet()));
  }

  /**
   * As {@link #contextFor}, for a session's own report: what it owes a judgement on, and whether
   * its picture is there.
   */
  public MessageContext sessionContextFor(String taskId) {
    Optional<TaskState> task = stateService.task(taskId);
    boolean visualMissing =
        task.map(taskState -> taskState.placement().worktreePath())
            .filter(path -> !path.isBlank())
            .map(path -> !Files.isRegularFile(Path.of(path, Artifact.VISUAL.fileName())))
            .orElse(false);
    return contextFor(taskId)
        .withSwitchesOn(configService.load().agent().switchesOn())
        .withFirstReport(task.filter(one -> one.standing().status() == TaskStatus.NEW).isPresent())
        .withVisualMissing(visualMissing);
  }

  /**
   * The task's repositories, primary first: which link a human follows first is the session's own.
   */
  private List<String> known(String taskId) {
    return stateService
        .task(taskId)
        .map(taskState -> taskState.placement().projects())
        .orElse(List.of());
  }
}
