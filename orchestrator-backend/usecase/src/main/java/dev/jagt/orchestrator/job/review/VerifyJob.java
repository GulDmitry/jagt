package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.capability.Watch;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.job.TaskJob;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.turn.Step;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Runs the project's own command, then the plan's acceptance probes, for every task waiting at
 * VERIFYING. Green hands the round on to the human; red goes back to the agent with the output, so
 * nobody opens a code viewer on a tree that does not build. A tree already failed on is run once
 * more, never stopped on the earlier output.
 */
@Service
@RequiredArgsConstructor
public class VerifyJob implements TaskJob {

  private final StateService stateService;
  private final Verification verification;
  private final AgentStatusReports statusReports;
  private final VerifyRounds rounds;
  private final TaskStacks stacks;

  @Override
  public String id() {
    return "verify";
  }

  @Override
  public Serves serves() {
    return Serves.TASKS;
  }

  @Override
  public String describe() {
    return "run each project's own command before a hand-back reaches a human";
  }

  @Override
  public Duration every() {
    return Duration.ofSeconds(20);
  }

  @Override
  public Watch watch() {
    return Watch.defaults()
        .withStatuses(StageStatuses::awaitingVerification)
        .withReports(report -> !report.asks());
  }

  @Override
  public JobOutcome run(String taskId, TaskState task) {
    try {
      verify(taskId, task);
    } finally {
      stacks.suspend(task);
    }
    return JobOutcome.ran();
  }

  private void verify(String taskId, TaskState task) {
    rounds.started(taskId);
    Optional<String> key = verification.key(task);
    if (rounds.stopPending(task, key)) {
      return;
    }
    List<String> failures =
        rounds.timed(
            taskId,
            task,
            "verify",
            verification.runs(task),
            () -> verification.failures(task, () -> rounds.started(taskId)),
            List::isEmpty);
    List<String> refused = failures.stream().filter(NoVerdict::in).toList();
    List<String> real = failures.stream().filter(said -> !refused.contains(said)).toList();
    if (!real.isEmpty()) {
      if (rounds.stillThisRound(taskId, task, Step.VERIFY)) {
        rounds.returned(
            taskId,
            task,
            key,
            Step.VERIFY,
            String.join("\n\n", real),
            "verification failed; relayed");
      }
      return;
    }
    probeRound(taskId, task, key, refused);
  }

  private void probeRound(
      String taskId, TaskState task, Optional<String> key, List<String> refusedCommands) {
    List<Probe> probed =
        rounds.timed(
            taskId,
            task,
            "probe",
            !task.gate().probes().isEmpty(),
            () -> verification.probed(taskId, task, () -> rounds.started(taskId)),
            run -> run.stream().noneMatch(Probe::failed));
    if (!rounds.stillThisRound(taskId, task, Step.PROBES)) {
      return;
    }
    if (!probed.isEmpty()) {
      stateService.reduce(
          taskId, (reducer, current) -> reducer.records().probesRecorded(current, probed));
    }
    List<Probe> failing = probed.stream().filter(Probe::failed).toList();
    List<Probe> rejected = failing.stream().filter(NoVerdict::in).toList();
    List<String> unverified =
        Stream.concat(
                refusedCommands.stream()
                    .map(said -> NoVerdict.named(said.lines().findFirst().orElse(said), said)),
                rejected.stream().map(NoVerdict::named))
            .toList();
    if (!unverified.isEmpty()) {
      rounds.unverified(taskId, unverified);
    }
    List<Probe> failed = failing.stream().filter(probe -> !rejected.contains(probe)).toList();
    if (failed.isEmpty()) {
      statusReports.verified(true, "verified", taskId);
      return;
    }
    rounds.returned(
        taskId,
        task,
        key,
        Step.PROBES,
        failed.stream().map(Probe::result).collect(Collectors.joining("\n\n")),
        "plan probe failed; relayed");
  }
}
