package dev.jagt.orchestrator.capability.session;

import dev.jagt.orchestrator.flow.capability.Outcome;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.capability.TaskCapability;
import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.WorktreeSetup;
import dev.jagt.orchestrator.service.git.GitCommands;
import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class RefreshFilesCapability implements TaskCapability {

  private final StateService stateService;
  private final ConfigService configService;
  private final WorktreeSetup setup;
  private final GitCommands git;

  @Override
  public TaskAction action() {
    return TaskAction.REFRESH;
  }

  @Override
  public Outcome run(String taskId) {
    String id = stateService.canonicalTaskId(taskId);
    TaskState task = stateService.task(id).orElseThrow(() -> Refusal.noSuchTask(taskId));
    int copied = 0;
    int skipped = 0;
    for (TaskRepo repo : task.repos()) {
      if (repo.project() == null || repo.worktreePath() == null) {
        continue;
      }
      try {
        Path worktree = Path.of(repo.worktreePath());
        WorktreeFiles.Refreshed done =
            setup.refreshLocalFiles(
                configService.project(repo.project()), worktree, tracked(worktree));
        copied += done.copied();
        skipped += done.skipped();
      } catch (UncheckedIOException | IllegalArgumentException | IllegalStateException failure) {
        log.atWarn()
            .setMessage("local files refresh failed")
            .addKeyValue("task", id)
            .addKeyValue("project", repo.project())
            .addKeyValue("cause", Causes.of(failure))
            .addKeyValue("effect", "the repositories after this one were not refreshed")
            .log();
        return Outcome.partial(
            "refresh " + id + ": failed in " + repo.project() + ": " + Causes.of(failure),
            null,
            failure);
      }
    }
    return Outcome.ok(
        "refresh "
            + id
            + ": finished, "
            + copied
            + " file(s) copied from the base, "
            + skipped
            + " tracked by git left as they are");
  }

  private Set<String> tracked(Path worktree) {
    String listed =
        git.run(worktree, List.of("git", "ls-files", "-z"))
            .expectSuccess("git ls-files in " + worktree)
            .stdout();
    return Arrays.stream(listed.split("\0"))
        .filter(name -> !name.isEmpty())
        .collect(Collectors.toSet());
  }
}
