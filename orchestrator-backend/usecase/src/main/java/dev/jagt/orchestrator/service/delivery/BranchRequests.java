package dev.jagt.orchestrator.service.delivery;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.BranchPosition;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * The request the code host holds open from a task's branch, read by the branch's name, whatever
 * tool opened it: the one read that finds a request jagt never recorded.
 */
@Component
@RequiredArgsConstructor
public class BranchRequests {

  private final CodeHost host;
  private final ConfigService configService;
  private final RepositoryReads reads;
  private final BranchPosition position;

  /**
   * The host's answer for each repository with a code host, no request recorded and a project
   * {@code skipped} passes over, by project; a blank answer is no open request.
   */
  public Map<String, Reading<String>> unrecorded(
      TaskState task, String branch, Predicate<String> skipped) {
    ConfigFile config = configService.load();
    Map<String, Reading<String>> read = new LinkedHashMap<>();
    for (TaskRepo repo : task.repos()) {
      String project = Objects.requireNonNull(repo.project());
      if (!repo.hasReviewRequest() && !config.hasNoCodeHost(project) && !skipped.test(project)) {
        read.put(project, host.openRequestOf(project, remoteUrl(project), branch));
      }
    }
    return read;
  }

  /** The repository's branch is on its remote. */
  public boolean pushed(TaskRepo repo) {
    return position
        .pushedTip(
            projectPath(Objects.requireNonNull(repo.project())),
            Path.of(Objects.requireNonNull(repo.worktreePath())))
        .isPresent();
  }

  private String remoteUrl(String project) {
    return reads.remoteUrl(projectPath(project));
  }

  private Path projectPath(String project) {
    return Path.of(configService.project(project).path());
  }
}
