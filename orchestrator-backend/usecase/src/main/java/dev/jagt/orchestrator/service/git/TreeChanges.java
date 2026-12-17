package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What a worktree holds uncommitted; jagt's own generated files never count as work. */
@Service
@RequiredArgsConstructor
public class TreeChanges {

  private final GitCommands git;
  private final AgentFiles agentRuntime;

  static List<String> branchNames(String stdout) {
    if (stdout == null || stdout.isBlank()) {
      return List.of();
    }
    return stdout.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
  }

  /**
   * Whether the agent's work is sitting in this worktree uncommitted. jagt's own generated files
   * are excluded exactly as they are from a commit, so a freshly provisioned worktree does not read
   * as work.
   */
  public boolean hasUncommittedChanges(Path projectPath, Path worktree) {
    return changed(projectPath, worktree, List.of("git", "status", "--porcelain"));
  }

  /** As {@link #hasUncommittedChanges}, an untracked file not counting. */
  public boolean hasTrackedChanges(Path projectPath, Path worktree) {
    return changed(
        projectPath, worktree, List.of("git", "status", "--porcelain", "--untracked-files=no"));
  }

  private boolean changed(Path projectPath, Path worktree, List<String> status) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    return git.locked(
        projectPath,
        () ->
            branchNames(
                    git.run(worktree, status).expectSuccess("git status in " + worktree).stdout())
                .stream()
                .map(TreeChanges::changedPath)
                .anyMatch(path -> !generated.contains(path)));
  }

  /**
   * One string that changes with any edit to the worktree's work, and with none of jagt's own
   * files.
   */
  public String treeState(Path projectPath, Path worktree) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    return git.locked(projectPath, () -> treeFingerprint(worktree, generated));
  }

  private String treeFingerprint(Path worktree, List<String> generated) {
    String head =
        git.run(worktree, List.of("git", "rev-parse", "HEAD"))
            .expectSuccess("git rev-parse in " + worktree)
            .stdout()
            .strip();
    String diff =
        git.run(worktree, List.of("git", "diff", "--no-ext-diff", "--no-textconv", "HEAD"))
            .expectSuccess("git diff in " + worktree)
            .stdout();
    String changed =
        branchNames(
                git.run(worktree, List.of("git", "status", "--porcelain"))
                    .expectSuccess("git status in " + worktree)
                    .stdout())
            .stream()
            .filter(line -> !generated.contains(changedPath(line)))
            .collect(java.util.stream.Collectors.joining("\n"));
    return head + ":" + Integer.toHexString((diff + changed).hashCode());
  }

  /**
   * The path out of one {@code git status --porcelain} line. Split at the FIRST space of the
   * stripped line rather than a fixed offset: the status field is one or two letters wide, and a
   * path may hold spaces of its own.
   */
  private static String changedPath(String porcelainLine) {
    int afterStatus = porcelainLine.indexOf(' ');
    String path =
        afterStatus < 0 ? porcelainLine : porcelainLine.substring(afterStatus + 1).strip();
    int renamed = path.indexOf(" -> ");
    return renamed < 0 ? path : path.substring(renamed + 4);
  }
}
