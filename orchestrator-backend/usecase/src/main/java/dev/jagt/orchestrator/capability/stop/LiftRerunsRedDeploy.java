package dev.jagt.orchestrator.capability.stop;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.CapabilityInterceptor;
import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.deploy.Deployment;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * A human's lift of a task held at {@code DEPLOY_CONFLICT} by a red pipeline runs the failed jobs
 * of that pipeline again, so a red that died on the host's side is not left for the session.
 */
public record LiftRerunsRedDeploy(StateService stateService, CodeHost codeHost)
    implements CapabilityInterceptor {

  private static final Set<ActionOrigin> HUMAN =
      EnumSet.of(ActionOrigin.BOARD, ActionOrigin.PALETTE);

  @Override
  public TaskAction action() {
    return TaskAction.LIFT;
  }

  @Override
  public Outcome around(String taskId, Supplier<Outcome> work) {
    List<Deployment.Target> red =
        HUMAN.contains(OriginContext.current()) ? redTargets(taskId) : List.of();
    Outcome lifted = work.get();
    if (red.isEmpty()) {
      return lifted;
    }
    String reran = red.stream().map(this::rerun).collect(Collectors.joining(", "));
    return new Outcome(
        lifted.kind(),
        lifted.message() + "; red deploy pipeline " + reran,
        lifted.stamp(),
        lifted.stampMeans(),
        lifted.cause());
  }

  private List<Deployment.Target> redTargets(String taskId) {
    return stateService
        .task(taskId)
        .filter(task -> StageStatuses.deployConflicted(task.standing().status()))
        .map(LiftRerunsRedDeploy::redTargets)
        .orElse(List.of());
  }

  private static List<Deployment.Target> redTargets(TaskState task) {
    Deployment deployment = task.work().deploymentOrNone();
    return deployment.heldByRedPipeline()
        ? deployment.targets().stream()
            .filter(Deployment.Target::conflicted)
            .filter(target -> target.redUrl() != null)
            .toList()
        : List.of();
  }

  private String rerun(Deployment.Target target) {
    Answer<String> sent =
        codeHost.retryFailed(target.project(), Objects.requireNonNull(target.redUrl()));
    return target.project()
        + (sent.facts().isPresent() ? " re-run" : " not re-run: " + sent.failure());
  }
}
