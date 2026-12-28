package dev.jagt.orchestrator.job.deploy;

import dev.jagt.orchestrator.flow.DeployReports;
import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.stop.StopDoors;
import dev.jagt.orchestrator.service.turn.StepDoors;
import dev.jagt.orchestrator.service.turn.StepRelay;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.turn.Step;
import dev.jagt.orchestrator.task.turn.Turn;
import java.time.Duration;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * Asks every deployed task's session to check the change where it landed, once per deploy, as the
 * brief's deploy section says, and only once the pipeline jagt reads on each deploy commit is
 * green; until then the card says what the deploy waits on. A check that fails is the session's
 * IN_PROGRESS, and the round goes round again: reviewed, deployed, checked.
 */
@Service
public class DeployCheckJob implements TaskJob {

  private static final Step STEP = Step.DEPLOY;
  public static final Duration READ_EVERY = Duration.ofMinutes(1);

  private final ConfigService configService;
  private final StepDoors steps;
  private final DeployReadCounts reads;
  private final DeployReports reports;
  private final DeployLandings landings;

  public DeployCheckJob(
      ConfigService configService,
      StepDoors steps,
      DeployPipelines pipelines,
      DeployReports reports,
      StopDoors doors) {
    this.configService = configService;
    this.steps = steps;
    this.reports = reports;
    reads = new DeployReadCounts(pipelines, reports, doors);
    landings = new DeployLandings(configService);
  }

  @Override
  public String id() {
    return "deploy-check";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "ask each deployed task's session to check the change where it landed, once its pipeline"
        + " is green";
  }

  @Override
  public Duration every() {
    return READ_EVERY;
  }

  @Override
  public Watch watch() {
    return Watch.defaults()
        .withStatuses(StageStatuses::checkedWhereItLanded)
        .withStops(StopKind.NONE, StopKind.DEPLOY_READ);
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    if (task.work().stopped()) {
      return reads.readStopped(taskId, task);
    }
    return landings
        .landed(taskId, task)
        .map(landed -> check(taskId, task, landed))
        .orElseGet(JobOutcome::ran);
  }

  private JobOutcome check(String taskId, TaskState task, String landed) {
    if (!asked(task, Turn.digestOf(landed))) {
      return settle(taskId, task, landed);
    }
    if (!DeployReadCounts.bareOf(task).isEmpty()) {
      return reads.readLate(taskId, task);
    }
    if (Objects.requireNonNull(task.work().deployment()).undecided()) {
      reports.deployGreen(taskId, DeployReadCounts.readAt(task));
    }
    return JobOutcome.ran();
  }

  private JobOutcome settle(String taskId, TaskState task, String landed) {
    DeployPipelines.Reading reading = reads.read(taskId, task).reading();
    Generation at = DeployReadCounts.readAt(task);
    String stamp = "deployed to " + landings.deployBranches(task);
    switch (reading.kind()) {
      case GREEN -> {
        reads.markBare(taskId, task, reading.bare());
        reports.deployGreen(taskId, at);
        reports.deployLine(taskId, at, stamp);
        if (configService.anyCheckerEnabled() || relayed(taskId, landed)) {
          reports.deployAsked(taskId, Turn.digestOf(landed));
        }
      }
      case RED ->
          reports.deployRed(taskId, at, reading.project(), reading.said() + " " + reading.url());
      default ->
          reports.deployLine(taskId, at, stamp + " — waiting on its pipeline: " + reading.said());
    }
    return reading.outcome();
  }

  private boolean relayed(String taskId, String landed) {
    return steps
        .relay()
        .relay(taskId, STEP, landed, StepRelay.Delivery.CONTEXT, steps.standing().standing(taskId));
  }

  private static boolean asked(TaskState task, String digest) {
    return digest.equals(task.work().deploymentOrNone().askedDigest());
  }
}
