package dev.jagt.orchestrator.service.report.handback;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.BuildOutput;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.plan.BuildToolCrash;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Runs a project's verify command in a repository's worktree, once more after a build-tool crash,
 * and says each run it made: a green run is otherwise silent.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VerifyCommand {

  private final Processes processes;
  private final Clock clock;

  public Processes.Result run(TaskRepo repo, ProjectConfig project, List<String> command) {
    Processes.Result result = once(repo, project, command);
    if (result.exitCode() == 0 || !BuildToolCrash.in(BuildOutput.tail(result))) {
      return result;
    }
    log.atInfo()
        .setMessage("verification run again")
        .addKeyValue("project", repo.project())
        .addKeyValue(
            "cause", Causes.named(BuildToolCrash.error(BuildOutput.tail(result)).orElse("")))
        .log();
    return once(repo, project, command);
  }

  private Processes.Result once(TaskRepo repo, ProjectConfig project, List<String> command) {
    long from = clock.millis();
    Processes.Result result =
        processes.run(Path.of(repo.worktreePath()), project.verifyTimeoutOrDefault(), command);
    log.atInfo()
        .setMessage("verification ran")
        .addKeyValue("project", repo.project())
        .addKeyValue("cmd", String.join(" ", command))
        .addKeyValue("exit", result.exitCode())
        .addKeyValue("tookMs", clock.millis() - from)
        .log();
    return result;
  }
}
