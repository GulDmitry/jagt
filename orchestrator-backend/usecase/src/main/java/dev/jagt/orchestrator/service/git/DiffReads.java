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

  /** The most any one git read holds in memory. */
  public static final int MAX_READ = 100_000;

  private final GitCommands git;
  private final AgentFiles agentRuntime;
  private final BoundedGit bounded;

  /**
   * Everything the worktree changed since it left its base, committed and not, its patch read up to
   * {@code maxChars}; new files by name.
   */
  public Changes changesSince(Path projectPath, Path worktree, String baseBranch, int maxChars) {
    return git.locked(
        projectPath,
        () -> changesFrom(worktree, mergeBase(projectPath, worktree, baseBranch), maxChars));
  }

  /**
   * What the worktree changed since {@code base}, committed and not, its patch read up to {@code
   * maxChars}; new files by name. The caller holds the repository's lock.
   */
  Changes changesFrom(Path worktree, String base, int maxChars) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    String patch =
        bounded
            .run(worktree, maxChars, List.of("git", "diff", "--no-color", "--no-ext-diff", base))
            .expectSuccess("git diff in " + worktree)
            .stdout();
    boolean cut = patch.length() >= maxChars;
    Totals totals =
        cut
            ? Totals.ofShortstat(
                git.run(worktree, List.of("git", "diff", "--shortstat", base))
                    .expectSuccess("git diff --shortstat in " + worktree)
                    .stdout())
            : Totals.NONE;
    List<String> complete = untracked(worktree, maxChars, generated);
    return new Changes(patch, cut, totals, complete);
  }

  private List<String> untracked(Path worktree, int maxChars, List<String> generated) {
    String listed =
        bounded
            .run(worktree, maxChars, List.of("git", "ls-files", "--others", "--exclude-standard"))
            .expectSuccess("git ls-files in " + worktree)
            .stdout();
    List<String> named = TreeChanges.branchNames(listed);
    List<String> complete =
        listed.length() >= maxChars ? named.subList(0, named.size() - 1) : named;
    return complete.stream().filter(path -> !generated.contains(path)).toList();
  }

  /**
   * Names everything the worktree changed since its base, whole patch included however large: moves
   * with any edit to it, stays the same when it is committed.
   */
  public String fingerprintSince(Path projectPath, Path worktree, String baseBranch) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    return git.locked(
        projectPath,
        () ->
            bounded.digest(
                    worktree,
                    List.of(
                        "git",
                        "diff",
                        "--no-color",
                        "--no-ext-diff",
                        mergeBase(projectPath, worktree, baseBranch)))
                + untracked(worktree, MAX_READ, generated));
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
    String base = mergeBase(projectPath, worktree, baseBranch);
    String diff =
        bounded
            .run(
                worktree,
                MAX_READ,
                List.of(
                    "git",
                    "diff",
                    "--no-color",
                    "--no-ext-diff",
                    "--no-textconv",
                    "--no-renames",
                    "-U0",
                    base))
            .expectSuccess("git diff in " + worktree)
            .stdout();
    String totals =
        diff.length() >= MAX_READ
            ? git.run(worktree, List.of("git", "diff", "--shortstat", base))
                .expectSuccess("git diff --shortstat in " + worktree)
                .stdout()
            : "";
    String stable =
        diff.lines()
            .filter(line -> !line.startsWith("index "))
            .map(line -> line.startsWith("@@") ? "@@" : line)
            .collect(Collectors.joining("\n"));
    return Optional.of(HexFormat.of().formatHex(sha256(stable + totals)));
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
