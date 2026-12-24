package dev.jagt.orchestrator.service.report;

import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.ReportTemplates;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.delivery.ShipModes;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PlanGate;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** What the rules may ask about the task a message is about. */
@Component
@RequiredArgsConstructor
public class MessageContexts {

  private final StateService stateService;
  private final ConfigService configService;
  private final PictureProblems pictures;
  private final ShipModes shipModes;

  public MessageContext contextFor(String taskId) {
    ConfigFile config = configService.load();
    MessageContext context =
        new MessageContext(
                known(taskId),
                stateService
                    .task(taskId)
                    .filter(task -> task.gate().planGate() == PlanGate.REQUIRED)
                    .isPresent(),
                List.copyOf(config.projects().keySet()))
            .withJagtOpensRequest(
                stateService.task(taskId).filter(shipModes::jagtShipsAll).isPresent());
    return reproduces(config, taskId) ? context : context.refusingReproduction();
  }

  private boolean reproduces(ConfigFile config, String taskId) {
    return known(taskId).stream()
        .map(config.projects()::get)
        .anyMatch(project -> project != null && project.setup().reproduces());
  }

  private Optional<String> pictureProblem(Path worktree, ConfigFile config) {
    return config.agent().visualizeOrDefault().diagramCheckedOrDefault()
        ? pictures.in(worktree)
        : pictures.missingIn(worktree);
  }

  /**
   * As {@link #contextFor}, for a session's own report: what it owes a judgement on, and what is
   * wrong with its picture, read only when a rule asks.
   */
  public MessageContext sessionContextFor(String taskId) {
    Optional<TaskState> task = stateService.task(taskId);
    ConfigFile config = configService.load();
    Supplier<String> visualProblem =
        () ->
            task.map(taskState -> taskState.placement().worktreePath())
                .filter(path -> !path.isBlank())
                .flatMap(path -> pictureProblem(Path.of(path), config))
                .orElse("");
    return contextFor(taskId)
        .withSwitchesOn(config.agent().switchesOn())
        .withFirstReport(task.filter(one -> one.standing().status() == TaskStatus.NEW).isPresent())
        .withVisualProblem(visualProblem)
        .withReportTemplate(ReportTemplates.of(config, known(taskId)));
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
