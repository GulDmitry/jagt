package dev.jagt.orchestrator.job.checker;

import dev.jagt.orchestrator.config.role.RoleDefinition;
import dev.jagt.orchestrator.config.role.RoleOptions;
import dev.jagt.orchestrator.flow.CheckerPhase;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.flow.session.StopKind;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.job.checker.CheckerPrompts.CheckedDeploy;
import dev.jagt.orchestrator.job.checker.CheckerReads.CheckedVerdict;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.role.RoleSettings;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.acceptance.AcceptanceVerdict;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * The after-deploy check where the role is enabled: one acceptance run per deploy, opened once the
 * deploy's pipelines are green. {@link DeployCheckJob} asks the session nothing then, so a deploy
 * is never checked twice.
 */
@RequiredArgsConstructor
public class CheckerCheckJob implements TaskJob {

  private final RoleSettings settings;
  private final CheckerPrompts prompts;
  private final CheckerReads reads;
  private final CheckerRecords records;
  private final CheckerOutcomes outcomes;
  private final CheckerDeployJobs deployJobs;

  @Override
  public String id() {
    return settings.role().id() + "-check";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "check each deployed change against its ticket on the environments"
        + " roles.acceptance.environments names";
  }

  @Override
  public Duration every() {
    return Duration.ofMinutes(1);
  }

  @Override
  public Watch watch() {
    return Watch.defaults()
        .withStatuses(StageStatuses::checkedWhereItLanded)
        .withStops(StopKind.NONE, StopKind.INPUT_READ);
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    RoleOptions acceptance = settings.load();
    Optional<Deployment> open = openFor(task, acceptance);
    if (open.isEmpty()) {
      return JobOutcome.ran();
    }
    String digest = Objects.requireNonNull(open.get().askedDigest());
    if (records.settled(taskId, digest)) {
      return JobOutcome.ran();
    }
    Optional<String> missing = prompts.missingInput(taskId, task);
    if (missing.isPresent()) {
      if (!task.work().stopped()) {
        outcomes.unread(taskId, missing.get());
      }
      return JobOutcome.ran();
    }
    if (task.work().stopped()) {
      outcomes.inputsRead(taskId);
    }
    String worktree = Objects.requireNonNull(task.placement().worktreePath());
    String sha = open.get().tips();
    RoleDefinition.Checking steps = settings.role().checking();
    String step =
        CheckerPhase.of(task, settings.role().id()) == CheckerPhase.READING
            ? steps.againStep()
            : steps.checkStep();
    CheckedVerdict checked =
        reads.check(
            taskId,
            step,
            digest,
            prompts.accept(
                CheckedDeploy.of(taskId, worktree, sha)
                    .withDeployJobs(deployJobs.briefOf(task, open.get())),
                acceptance,
                step),
            prompts.criteriaOf(taskId));
    Answer<AcceptanceVerdict> answer = checked.answer();
    AcceptanceVerdict verdict =
        answer.facts().orElse(AcceptanceVerdict.failed(sha, answer.failure()));
    records.put(
        taskId, digest, sha, outcomes.apply(taskId, task, verdict), verdict.flows().environment());
    return checked.workspaceFailure().isBlank()
        ? JobOutcome.of(answer)
        : JobOutcome.faulted(checked.workspaceFailure());
  }

  /**
   * The deployment where a check may open: the role is on and every predicate its trigger names
   * holds.
   */
  private Optional<Deployment> openFor(TaskState task, RoleOptions config) {
    List<String> trigger = settings.role().trigger().trigger();
    return Optional.ofNullable(task.work().deployment())
        .filter(deployment ->
            config.enabled()
                && deployment.askedDigest() != null
                && trigger.stream().allMatch(predicate -> holds(predicate, deployment, config)));
  }

  private static boolean holds(String predicate, Deployment deployment, RoleOptions config) {
    return switch (predicate) {
      case "deployed" -> deployment.live();
      case "pipelines-green" -> deployment.askedDigest() != null;
      case "environment-named" -> !config.environments().isEmpty();
      case null, default -> false;
    };
  }
}
