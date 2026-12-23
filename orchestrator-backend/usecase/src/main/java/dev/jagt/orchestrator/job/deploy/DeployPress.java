package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.HandOverStatuses;
import dev.jagt.orchestrator.flow.capability.Facts;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.stereotype.Component;

/**
 * The deploy presses jagt makes through the door a human's press uses: a request the code host
 * approved, once, and a press that stopped part way, finished from the steps it recorded.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DeployPress {

  private static final String MARK = "deploy-on-approval";

  private final ConfigService configService;
  private final CommandService commands;
  private final StateService stateService;

  public void onApproval(String taskId) {
    if (!configService.load().deploy().onApprovalOrDefault()) {
      return;
    }
    stateService
        .task(taskId)
        .filter(current -> TaskStatus.APPROVED == current.standing().status())
        .filter(Facts::checksGreen)
        .filter(current -> !Facts.unverifiedStands(current))
        .map(current -> String.valueOf(current.standing().statusSince()))
        .filter(arrival -> unmarked(taskId, arrival))
        .ifPresent(arrival -> {
          stateService.reduce(
              taskId, (reducer, current) -> reducer.books().marked(current, MARK, arrival));
          press(taskId, ActionOrigin.CODE_HOST);
        });
  }

  private boolean unmarked(String taskId, String arrival) {
    return stateService
        .task(taskId)
        .filter(current -> !current.work().turnOrNone().marked(MARK, arrival))
        .isPresent();
  }

  public void finish(String taskId) {
    boolean unfinished =
        stateService
            .task(taskId)
            .filter(task -> HandOverStatuses.awaitsApproval(task.standing().status()))
            .map(task -> task.work().deploymentOrNone().targets())
            .filter(targets -> targets.stream().anyMatch(target -> !target.landed()))
            .isPresent();
    if (unfinished) {
      press(taskId, ActionOrigin.JAGT);
    }
  }

  private void press(String taskId, ActionOrigin origin) {
    try {
      OriginContext.as(origin, () -> commands.execute(taskId, TaskAction.DEPLOY));
    } catch (IllegalArgumentException | IllegalStateException refused) {
      LoggingEventBuilder event =
          origin == ActionOrigin.CODE_HOST
              ? log.atWarn().setMessage("deploy on approval refused")
              : log.atWarn().setMessage("deploy finish refused");
      event.addKeyValue("task", taskId).addKeyValue("cause", Causes.of(refused)).log();
    }
  }
}
