package dev.jagt.orchestrator.job.reconcile;

import dev.jagt.orchestrator.flow.ProgressStep;
import dev.jagt.orchestrator.flow.StageStatuses;
import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.port.reach.CredentialRejection;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.Verification;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.plan.Probe;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.task.turn.AgentReport;
import dev.jagt.orchestrator.task.turn.ToldOnce;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * A run silent past its deadline waits for the next run; silent twice, the task is handed to the
 * human, saying the verification did not run. A failure on a tree already failed stops the task.
 */
@Service
@RequiredArgsConstructor
public class VerificationEffect implements StepEffect {

  static final String NOT_RUN = "verification did not run: no verdict came within its deadline";

  private final Verification verification;
  private final TaskStops stops;
  private final AgentStatusReports statusReports;
  private final StateService state;
  private final StandingClaims claims;

  private static final int MAX_FILES = 10;

  @Override
  public ProgressStep step() {
    return new ProgressStep.Verifying();
  }

  @Override
  public void rerun(String taskId) {}

  @Override
  public void repeated(String taskId) {
    state.task(taskId).ifPresent(task -> stopOnRepeat(taskId, task));
  }

  @Override
  public void retry(String taskId) {}

  @Override
  public void restart(String taskId) {}

  @Override
  public void handBack(String taskId, long statusSince) {
    state
        .task(taskId)
        .filter(task ->
            StageStatuses.awaitingVerification(task.standing().status())
                && task.standing().statusSince() == statusSince)
        .ifPresent(_ -> statusReports.verified(true, NOT_RUN, taskId));
  }

  private void stopOnRepeat(String taskId, TaskState task) {
    List<String> base =
        verification.failingOutsideTheDiff(
            task, task.round().toldOrNone().valueOf(ToldOnce.Kind.VERIFY_OUTPUT));
    Optional<EnvironmentFault> environment =
        EnvironmentFault.in(task.round().toldOrNone().valueOf(ToldOnce.Kind.VERIFY_OUTPUT));
    if (base.isEmpty() && environment.isPresent()) {
      if (!task.standing().report().asks()) {
        claims.ask(
            taskId,
            AgentReport.QUESTION,
            environment.get().question(standing(task)) + failedOutput(task));
      }
      return;
    }
    if (base.isEmpty()) {
      stops.stop(
          taskId,
          TaskStop.Trigger.UNCHANGED_FAILURE,
          "handed back the tree its verification failed on: "
              + standing(task)
              + failedOutput(task));
      return;
    }
    String more = base.size() > MAX_FILES ? ", +" + (base.size() - MAX_FILES) + " more" : "";
    stops.stop(
        taskId,
        TaskStop.Trigger.BASE_RED,
        "verification fails only in files the task did not change: "
            + String.join(", ", base.stream().limit(MAX_FILES).toList())
            + more
            + failedOutput(task));
  }

  private static String failedOutput(TaskState task) {
    String output = task.round().toldOrNone().valueOf(ToldOnce.Kind.VERIFY_OUTPUT);
    return output.isEmpty() ? "" : "\n" + output;
  }

  private static String standing(TaskState task) {
    String probes =
        task.gate().probes().stream()
            .filter(Probe::failed)
            .map(Probe::toString)
            .collect(Collectors.joining("; "));
    return probes.isEmpty() ? "the project's verify command" : probes;
  }

  /** A failed run's output saying the environment, not the tree, failed it, with the fix. */
  enum EnvironmentFault {
    DATABASE_STATE(
        "the database is not in the state the tests need",
        "reset or migrate the database the verify command uses, then lift",
        "(?i)(detected failed migration|contains a failed migration|migration checksum mismatch"
            + "|database \"?\\w+\"? already exists|relation \"[^\"]+\" already exists"
            + "|table '[^']+' already exists)"),
    STACK_DOWN(
        "a service the verify command needs is not running",
        "start the stack the verify command needs (for example `docker compose up -d --wait`),"
            + " then lift",
        "(?i)(cannot connect to the docker daemon|connection refused|communications link failure"
            + "|could not connect to server)"),
    CI_VARIABLE(
        "a variable the verify command reads is not set",
        "set the variable named in the output in the environment of jagt, then lift",
        "(?i)(could not resolve placeholder|environment variable \\S+ (?:is )?(?:not set|missing"
            + "|required)|\\b\\w+ (?:environment )?variable is (?:not set|missing|required))"),
    REGISTRY(
        "the package registry refused the credential",
        "renew the registry credential the build reads, then lift",
        "(?!)");

    private final String cause;
    private final String fix;
    private final Pattern sign;

    EnvironmentFault(String cause, String fix, String sign) {
      this.cause = cause;
      this.fix = fix;
      this.sign = Pattern.compile(sign);
    }

    /**
     * The fault the output names; EMPTY where it names none. The registry refusal is read by the
     * seam's own rule, so its pattern never matches.
     */
    static Optional<EnvironmentFault> in(String output) {
      if (CredentialRejection.inBuildLog(output)) {
        return Optional.of(REGISTRY);
      }
      return Arrays.stream(values()).filter(fault -> fault.sign.matcher(output).find()).findFirst();
    }

    String question(String standing) {
      return standing
          + " failed twice on the same tree, and the output says "
          + cause
          + ". Fix: "
          + fix
          + ".";
    }
  }
}
