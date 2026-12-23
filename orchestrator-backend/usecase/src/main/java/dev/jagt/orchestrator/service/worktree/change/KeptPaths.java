package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.worktree.LocalFiles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Whether a task changed a path that the globs of one of its projects name. */
@Component
@RequiredArgsConstructor
@Slf4j
public class KeptPaths {

  /** Named where a path nobody could read may be one of the kept ones. */
  public static final String UNREAD = "unread";

  private final ConfigService configService;
  private final WorktreeDiffs changes;

  /**
   * The first such path as {@code project/path}, or {@link #UNREAD}; empty where no project lists a
   * glob.
   */
  public Optional<String> touched(TaskState task, Function<ProjectConfig, List<String>> globsOf) {
    if (task.repos().stream().anyMatch(repo -> repo.project() == null)) {
      return Optional.of(UNREAD);
    }
    Map<String, List<String>> kept;
    try {
      kept =
          task.repos().stream()
              .map(TaskRepo::project)
              .map(Objects::requireNonNull)
              .distinct()
              .collect(
                  Collectors.toMap(
                      project -> project,
                      project -> globsOf.apply(configService.project(project))));
    } catch (IllegalArgumentException unknown) {
      log.atWarn()
          .setMessage("kept paths unread")
          .addKeyValue("cause", Causes.of(unknown))
          .addKeyValue("effect", "the paths count as possibly kept")
          .log();
      return Optional.of(UNREAD);
    }
    if (kept.values().stream().allMatch(List::isEmpty)) {
      return Optional.empty();
    }
    return changes
        .paths(task)
        .map(paths ->
            paths.entrySet().stream()
                .flatMap(repo ->
                    LocalFiles.firstMatching(
                        kept.getOrDefault(repo.getKey(), List.of()), repo.getValue())
                        .map(path -> repo.getKey() + "/" + path)
                        .stream())
                .findFirst())
        .orElse(Optional.of(UNREAD));
  }
}
