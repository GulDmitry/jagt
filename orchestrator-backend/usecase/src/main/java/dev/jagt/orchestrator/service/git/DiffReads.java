package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** What a worktree changed since it left its base, as text and as an identity. */
@Service
@RequiredArgsConstructor
public class DiffReads {

  private final GitCommands git;
  private final AgentFiles agentRuntime;

  /**
   * Everything the worktree changed since it left its base, committed and not; new files by name.
   */
  public String changesSince(Path projectPath, Path worktree, String baseBranch) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    return git.locked(
        projectPath, () -> diffWithNewFiles(projectPath, worktree, baseBranch, generated));
  }

  private String diffWithNewFiles(
      Path projectPath, Path worktree, String baseBranch, List<String> generated) {
    String diff =
        git.run(
                worktree,
                List.of(
                    "git",
                    "diff",
                    "--no-color",
                    "--no-ext-diff",
                    mergeBase(projectPath, worktree, baseBranch)))
            .expectSuccess("git diff in " + worktree)
            .stdout();
    List<String> added =
        TreeChanges.branchNames(
                git.run(worktree, List.of("git", "ls-files", "--others", "--exclude-standard"))
                    .expectSuccess("git ls-files in " + worktree)
                    .stdout())
            .stream()
            .filter(path -> !generated.contains(path))
            .toList();
    return added.isEmpty()
        ? diff
        : diff + "New files, not in the diff: " + String.join(", ", added) + "\n";
  }

  /** The commits since the worktree left its base at origin, one line each, newest first. */
  public String commitsSince(Path projectPath, Path worktree, String baseBranch) {
    return git.locked(
        projectPath,
        () ->
            git.run(
                    worktree,
                    List.of(
                        "git",
                        "log",
                        "--oneline",
                        "--no-color",
                        mergeBase(projectPath, worktree, baseBranch) + "..HEAD"))
                .expectSuccess("git log in " + worktree)
                .stdout());
  }

  /** Which files differ from the base, committed and not, with their line counts. */
  public String statSince(Path projectPath, Path worktree, String baseBranch) {
    return git.locked(
        projectPath,
        () ->
            git.run(
                    worktree,
                    List.of(
                        "git",
                        "diff",
                        "--stat",
                        "--no-color",
                        mergeBase(projectPath, worktree, baseBranch)))
                .expectSuccess("git diff --stat in " + worktree)
                .stdout());
  }

  /**
   * Identifies the work itself: unchanged by a move of the base, EMPTY while a file is new and
   * untracked.
   */
  public Optional<String> ownDiffId(Path projectPath, Path worktree, String baseBranch) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    return git.locked(
        projectPath, () -> stableDiffId(projectPath, worktree, baseBranch, generated));
  }

  private Optional<String> stableDiffId(
      Path projectPath, Path worktree, String baseBranch, List<String> generated) {
    boolean untracked =
        TreeChanges.branchNames(
                git.run(worktree, List.of("git", "ls-files", "--others", "--exclude-standard"))
                    .expectSuccess("git ls-files in " + worktree)
                    .stdout())
            .stream()
            .anyMatch(path -> !generated.contains(path));
    if (untracked) {
      return Optional.empty();
    }
    String diff =
        git.run(
                worktree,
                List.of(
                    "git",
                    "diff",
                    "--no-color",
                    "--no-ext-diff",
                    "--no-textconv",
                    "--no-renames",
                    "-U0",
                    mergeBase(projectPath, worktree, baseBranch)))
            .expectSuccess("git diff in " + worktree)
            .stdout();
    String stable =
        diff.lines()
            .filter(line -> !line.startsWith("index "))
            .map(line -> line.startsWith("@@") ? "@@" : line)
            .collect(Collectors.joining("\n"));
    return Optional.of(HexFormat.of().formatHex(sha256(stable)));
  }

  private static byte[] sha256(String text) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException missing) {
      throw new IllegalStateException("SHA-256 missing for a text of " + text.length(), missing);
    }
  }

  String mergeBase(Path projectPath, Path worktree, String baseBranch) {
    Remote remote = git.remote(projectPath);
    return git.run(
            worktree,
            List.of("git", "merge-base", remote.track(remote.branchOf(baseBranch)), "HEAD"))
        .expectSuccess("git merge-base in " + worktree)
        .stdout()
        .strip();
  }
}
