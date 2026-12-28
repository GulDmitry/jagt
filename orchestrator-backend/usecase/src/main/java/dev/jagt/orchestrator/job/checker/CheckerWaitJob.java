package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.config.role.RoleOptions.Environment;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.port.assistant.EnvironmentProbe;
import dev.jagt.orchestrator.service.role.RoleSettings;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;

/**
 * A check that found its environment down holds with nobody until every environment answers its
 * probe: its `landed` address where one is named, else its own. Then the same check runs again.
 */
@RequiredArgsConstructor
public class CheckerWaitJob implements TaskJob {

  private final RoleSettings settings;
  private final CheckerRecords records;
  private final EnvironmentProbe probe;

  @Override
  public String id() {
    return settings.role().id() + "-wait";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "run an acceptance check again once the environment it found down answers its probe";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public Watch watch() {
    return Watch.defaults()
        .withStatuses(StageStatuses::checkedWhereItLanded)
        .withStops(StopKind.NONE);
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    List<Environment> environments = settings.load().environments();
    records
        .latest(taskId)
        .filter(record -> record.ending() == AcceptanceEnding.WAITING)
        .ifPresent(record -> {
          if (!environments.isEmpty() && environments.stream().allMatch(this::answers)) {
            records.released(taskId, record.digest());
          }
        });
    return JobOutcome.ran();
  }

  private boolean answers(Environment environment) {
    String landed = environment.landed();
    return probe.answers(landed.isBlank() ? environment.url() : landed);
  }
}
