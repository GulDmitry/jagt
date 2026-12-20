package dev.jagt.orchestrator.service.worktree.change;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.git.ChangedFiles;
import dev.jagt.orchestrator.service.git.DiffReads;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.repo.TaskRepo;
import dev.jagt.orchestrator.task.turn.Turn;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** A task's changes since its base, as git reads them. */
@Service
@RequiredArgsConstructor
public class WorktreeDiffs {

  private static final int BUILD_CAPACITY = 256;

  private final ConfigService configService;

  private final DiffReads diffReads;

  private final ChangedFiles changedFiles;

  /**
   * Names the change itself, its whole diff however large: it stays the same when the work is
   * committed or pushed, and moves with any edit to it.
   */
  public String reviewKey(TaskState task) {
    StringBuilder key = new StringBuilder(BUILD_CAPACITY);
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      String fingerprint =
          readOrFailure(
              task,
              repo,
              here -> diffReads.fingerprintSince(here.projectPath(), here.worktree(), here.base()),
              failure -> "jagt could not read it: " + failure);
      key.append("# ").append(repo.project()).append('\n').append(fingerprint).append('\n');
    }
    return Turn.digestOf(key.toString());
  }

  /**
   * Each repository's changes since its base, or why they could not be read; past what a prompt
   * quotes, each repository's totals and the whole file diffs that fit its share.
   */
  public String diff(TaskState task) {
    return diffRead(task).text();
  }

  public DiffRead diffRead(TaskState task) {
    List<Object> parts = new ArrayList<>();
    List<String> failures = new ArrayList<>();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      parts.add(
          readOrFailure(
              task,
              repo,
              here ->
                  new QuotedDiff(
                      here.project(),
                      diffReads.changesSince(
                          here.projectPath(), here.worktree(), here.base(), DiffReads.MAX_READ)),
              failure -> {
                failures.add(failure);
                return "# " + repo.project() + "\njagt could not read it: " + failure + "\n";
              }));
    }
    return new DiffRead(quoted(parts), String.join("; ", failures));
  }

  private <T> T readOrFailure(
      TaskState task, TaskRepo repo, Function<RepoPlace, T> read, Function<String, T> failed) {
    String project = Objects.requireNonNull(repo.project());
    try {
      String base = task.ticket().baseBranchOr(configService.project(project).baseBranch());
      return read.apply(
          new RepoPlace(
              project,
              WorktreeRepos.projectPath(configService, project),
              Path.of(repo.worktreePath()),
              base));
    } catch (Processes.CommandFailed | IllegalArgumentException e) {
      WorktreeRepos.reportUnreadable(repo.worktreePath(), e);
      return failed.apply(String.valueOf(e.getMessage()));
    }
  }

  private static String quoted(List<Object> parts) {
    String whole =
        parts.stream()
            .map(part -> part instanceof QuotedDiff diff ? diff.whole() : (String) part)
            .collect(Collectors.joining());
    if (whole.length() <= DiffReads.MAX_READ) {
      return whole;
    }
    int share = DiffReads.MAX_READ / parts.size();
    return parts.stream()
        .map(part -> part instanceof QuotedDiff diff ? diff.within(share) : (String) part)
        .collect(Collectors.joining());
  }

  /**
   * Each repository's commits and changed files since its base, each at most {@code maxLines}
   * lines.
   */
  public String history(TaskState task, int maxLines) {
    StringBuilder history = new StringBuilder(BUILD_CAPACITY);
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      history.append("# %s\n".formatted(repo.project()));
      try {
        String project = Objects.requireNonNull(repo.project());
        String base = task.ticket().baseBranchOr(configService.project(project).baseBranch());
        Path worktree = Path.of(repo.worktreePath());
        history
            .append("commits:\n")
            .append(
                capped(
                    diffReads.commitsSince(
                        WorktreeRepos.projectPath(configService, project), worktree, base),
                    maxLines))
            .append("changed:\n")
            .append(
                capped(
                    diffReads.statSince(
                        WorktreeRepos.projectPath(configService, project), worktree, base),
                    maxLines));
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        WorktreeRepos.reportUnreadable(repo.worktreePath(), e);
        history.append("jagt could not read it: ").append(e.getMessage()).append('\n');
      }
    }
    return history.toString();
  }

  private static String capped(String lines, int maxLines) {
    List<String> all = lines.lines().toList();
    String kept =
        all.stream().limit(maxLines).collect(java.util.stream.Collectors.joining("\n", "", "\n"));
    return all.size() > maxLines
        ? kept + "... " + (all.size() - maxLines) + " more lines\n"
        : all.isEmpty() ? "(none)\n" : kept;
  }

  /**
   * Each repository's changed paths since its base, by project; EMPTY where git could not answer
   * for one.
   */
  public Optional<Map<String, List<String>>> paths(TaskState task) {
    Map<String, List<String>> paths = new LinkedHashMap<>();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      String project = Objects.requireNonNull(repo.project());
      try {
        String base = task.ticket().baseBranchOr(configService.project(project).baseBranch());
        paths.put(
            project,
            changedFiles.changedPaths(
                WorktreeRepos.projectPath(configService, project),
                Path.of(repo.worktreePath()),
                base));
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        WorktreeRepos.reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(paths);
  }

  /** Every repository's {@link DiffReads#ownDiffId}; EMPTY where one cannot say. */
  public Optional<String> ownDiff(TaskState task) {
    StringBuilder id = new StringBuilder();
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      String project = Objects.requireNonNull(repo.project());
      try {
        String base = task.ticket().baseBranchOr(configService.project(project).baseBranch());
        Optional<String> own =
            diffReads.ownDiffId(
                WorktreeRepos.projectPath(configService, project),
                Path.of(repo.worktreePath()),
                base);
        if (own.isEmpty()) {
          return Optional.empty();
        }
        id.append(own.get()).append(';');
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        WorktreeRepos.reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(id.toString());
  }

  /**
   * Lines the task added to every repository's agent files; EMPTY where git could not count them
   * for one.
   */
  public Optional<Integer> agentFileLinesAdded(TaskState task) {
    int added = 0;
    for (TaskRepo repo : WorktreeRepos.placed(task)) {
      try {
        String base =
            task.ticket()
                .baseBranchOr(
                    configService.project(Objects.requireNonNull(repo.project())).baseBranch());
        added +=
            changedFiles.agentFileLinesAdded(
                WorktreeRepos.projectPath(configService, Objects.requireNonNull(repo.project())),
                Path.of(repo.worktreePath()),
                base);
      } catch (Processes.CommandFailed | IllegalArgumentException e) {
        WorktreeRepos.reportUnreadable(repo.worktreePath(), e);
        return Optional.empty();
      }
    }
    return Optional.of(added);
  }

  /** A task's diff text, and why a repository's could not be read; blank when all were. */
  public record DiffRead(String text, String failure) {}

  private record RepoPlace(String project, Path projectPath, Path worktree, String base) {}
}
