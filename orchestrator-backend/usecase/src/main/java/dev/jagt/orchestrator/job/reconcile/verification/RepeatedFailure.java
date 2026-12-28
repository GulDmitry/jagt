package dev.jagt.orchestrator.job.reconcile.verification;

import dev.jagt.orchestrator.flow.StandingClaims;
import dev.jagt.orchestrator.port.reach.CredentialRejection;
import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import dev.jagt.orchestrator.service.Verification;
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
 * A failure on a tree already failed: a fault of the environment is asked of the human, a red base
 * or an unchanged failure stops the task.
 */
@Service
@RequiredArgsConstructor
public class RepeatedFailure {

  private static final int MAX_FILES = 10;

  private final Verification verification;
  private final TaskStops stops;
  private final StandingClaims claims;
  private final WorktreeContainers containers;

  public void stop(String taskId, TaskState task) {
    List<String> base =
        verification.failingOutsideTheDiff(
            task, task.round().toldOrNone().valueOf(ToldOnce.Kind.VERIFY_OUTPUT));
    Optional<EnvironmentFault> environment =
        EnvironmentFault.in(
            task.round().toldOrNone().valueOf(ToldOnce.Kind.VERIFY_OUTPUT), containers);
    if (base.isEmpty() && environment.isPresent()) {
      if (!task.standing().report().asks()) {
        claims.ask(
            taskId,
            AgentReport.QUESTION,
            environment.get().question(standing(task), containers) + failedOutput(task));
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
        "reset or migrate the database the verify command uses",
        "(?i)(detected failed migration|contains a failed migration|migration checksum mismatch"
            + "|database \"?\\w+\"? already exists|relation \"[^\"]+\" already exists"
            + "|table '[^']+' already exists)"),
    STACK_DOWN(
        "a service the verify command needs is not running",
        "start the stack the verify command needs",
        "(?i)(connection refused|communications link failure|could not connect to server)"),
    CI_VARIABLE(
        "a variable the verify command reads is not set",
        "set the variable named in the output in the environment of jagt",
        "(?i)(could not resolve placeholder|environment variable \\S+ (?:is )?(?:not set|missing"
            + "|required)|\\b\\w+ (?:environment )?variable is (?:not set|missing|required))"),
    REGISTRY(
        "the package registry refused the credential",
        "renew the registry credential the build reads",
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
    static Optional<EnvironmentFault> in(String output, WorktreeContainers containers) {
      if (CredentialRejection.inBuildLog(output)) {
        return Optional.of(REGISTRY);
      }
      if (containers.runtimeDown(output)) {
        return Optional.of(STACK_DOWN);
      }
      return Arrays.stream(values()).filter(fault -> fault.sign.matcher(output).find()).findFirst();
    }

    String question(String standing, WorktreeContainers containers) {
      String example =
          this == STACK_DOWN
              ? containers
                  .startCommand()
                  .map(command -> " (for example `" + command + "`)")
                  .orElse("")
              : "";
      return standing
          + " failed twice on the same tree, and the output says "
          + cause
          + ". Fix: "
          + fix
          + example
          + ", then lift.";
    }
  }
}
