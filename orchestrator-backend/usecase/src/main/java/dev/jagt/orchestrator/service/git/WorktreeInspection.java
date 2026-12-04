package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.agent.AgentRuntime;
import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * What a worktree holds against its base, read without touching it; jagt's own files never count as
 * work.
 */
@Service
@RequiredArgsConstructor
public class WorktreeInspection {

  private final GitCommands git;
  private final AgentRuntime agentRuntime;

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
                .map(WorktreeInspection::changedPath)
                .anyMatch(path -> !generated.contains(path)));
  }

  /**
   * One string that changes with any edit to the worktree's work, and with none of jagt's own
   * files.
   */
  public String treeState(Path projectPath, Path worktree) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    return git.locked(
        projectPath,
        () -> {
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
        });
  }

  /**
   * Whether this worktree's branch carries commits its target does not hold. Read in the worktree
   * against the remote-tracking ref the repository already has: a ship asks what is here, not what
   * the host has since gained.
   */
  public boolean aheadOfTarget(Path projectPath, Path worktree, String targetBranch) {
    Remote remote = git.remote(projectPath);
    return git.locked(
        projectPath,
        () ->
            !"0"
                .equals(
                    git.run(
                            worktree,
                            List.of(
                                "git",
                                "rev-list",
                                "--count",
                                remote.track(targetBranch) + "..HEAD"))
                        .expectSuccess("git rev-list count in " + worktree)
                        .stdout()
                        .trim()));
  }

  /**
   * Whether a merge commit of the remote's target, fetched now, took this worktree's HEAD in as a
   * parent: a branch cut from the target and never committed to is inside it too, and a squash or
   * fast-forward leaves no such parent. A fetch that fails throws: the answer is unknown, not "not
   * merged".
   */
  public boolean mergedIntoTarget(Path projectPath, Path worktree, String targetBranch) {
    Remote remote = git.remote(projectPath);
    return git.locked(
        projectPath,
        () -> {
          String target = remote.track(targetBranch);
          String fetched = projectPath + "\n" + target;
          if (!SweepFetches.made(fetched)) {
            git.fetchBranch(remote, worktree, targetBranch)
                .expectSuccess("git fetch " + target + " in " + worktree);
            SweepFetches.record(fetched);
          }
          String head =
              git.run(worktree, List.of("git", "rev-parse", "HEAD"))
                  .expectSuccess("git rev-parse in " + worktree)
                  .stdout()
                  .strip();
          return git.run(
                  worktree,
                  List.of(
                      "git",
                      "rev-list",
                      "--merges",
                      "--parents",
                      "--ancestry-path",
                      head + ".." + target))
              .stdout()
              .lines()
              .anyMatch(
                  line -> Stream.of(line.strip().split("\\s+")).skip(2).anyMatch(head::equals));
        });
  }

  /**
   * Whether HEAD is not what the remote holds; a branch never pushed has no such ref and counts as
   * new.
   */
  public boolean unpublished(Path projectPath, Path worktree) {
    Remote remote = git.remote(projectPath);
    return !remote.local()
        && git.locked(
            projectPath,
            () -> {
              String head =
                  git.run(worktree, List.of("git", "rev-parse", "HEAD"))
                      .expectSuccess("git rev-parse in " + worktree)
                      .stdout()
                      .strip();
              return pushedTipIn(remote, worktree).filter(head::equals).isEmpty();
            });
  }

  /** The commit the remote holds for this worktree's branch, empty for a branch never pushed. */
  public Optional<String> pushedTip(Path projectPath, Path worktree) {
    Remote remote = git.remote(projectPath);
    return remote.local()
        ? Optional.empty()
        : git.locked(projectPath, () -> pushedTipIn(remote, worktree));
  }

  private Optional<String> pushedTipIn(Remote remote, Path worktree) {
    String branch =
        git.run(worktree, List.of("git", "rev-parse", "--abbrev-ref", "HEAD"))
            .expectSuccess("git rev-parse branch in " + worktree)
            .stdout()
            .strip();
    var pushed =
        git.run(
            worktree,
            List.of("git", "rev-parse", "--verify", "--quiet", remote.trackingRef(branch)));
    return pushed.exitCode() == 0 ? Optional.of(pushed.stdout().strip()) : Optional.empty();
  }

  /**
   * Everything the worktree changed since it left its base, committed and not; new files by name.
   */
  public String changesSince(Path projectPath, Path worktree, String baseBranch) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    return git.locked(
        projectPath,
        () -> {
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
              branchNames(
                      git.run(
                              worktree,
                              List.of("git", "ls-files", "--others", "--exclude-standard"))
                          .expectSuccess("git ls-files in " + worktree)
                          .stdout())
                  .stream()
                  .filter(path -> !generated.contains(path))
                  .toList();
          return added.isEmpty()
              ? diff
              : diff + "New files, not in the diff: " + String.join(", ", added) + "\n";
        });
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
        projectPath,
        () -> {
          boolean untracked =
              branchNames(
                      git.run(
                              worktree,
                              List.of("git", "ls-files", "--others", "--exclude-standard"))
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
        });
  }

  private static byte[] sha256(String text) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
    } catch (NoSuchAlgorithmException missing) {
      throw new IllegalStateException(missing);
    }
  }

  /**
   * Every path the worktree changed since it left its base, committed and not, a rename as both.
   */
  public List<String> changedPaths(Path projectPath, Path worktree, String baseBranch) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    return git.locked(
        projectPath,
        () ->
            Stream.of(
                    List.of(
                        "git",
                        "diff",
                        "--name-only",
                        "--no-renames",
                        "-z",
                        mergeBase(projectPath, worktree, baseBranch)),
                    List.of("git", "ls-files", "--others", "--exclude-standard", "-z"))
                .flatMap(command ->
                    Arrays.stream(
                        git.run(worktree, command)
                            .expectSuccess(command.get(1) + " in " + worktree)
                            .stdout()
                            .split("\0")))
                .filter(path -> !path.isEmpty() && !generated.contains(path))
                .distinct()
                .toList());
  }

  /**
   * Net lines the worktree added to the repository's agent files since it left its base, committed
   * and not: per file, added minus removed, never below zero, so a replaced line is an edit.
   */
  public int agentFileLinesAdded(Path projectPath, Path worktree, String baseBranch) {
    return git.locked(
        projectPath,
        () -> {
          List<String> command =
              new ArrayList<>(
                  List.of(
                      "git",
                      "diff",
                      "--numstat",
                      mergeBase(projectPath, worktree, baseBranch),
                      "--"));
          command.addAll(agentRuntime.projectAgentFiles());
          return git.run(worktree, command)
              .expectSuccess("git diff --numstat in " + worktree)
              .stdout()
              .lines()
              .map(line -> line.split("\t", 3))
              .filter(cols -> cols[0].matches("\\d+") && cols[1].matches("\\d+"))
              .mapToInt(cols -> Math.max(0, Integer.parseInt(cols[0]) - Integer.parseInt(cols[1])))
              .sum();
        });
  }

  private String mergeBase(Path projectPath, Path worktree, String baseBranch) {
    Remote remote = git.remote(projectPath);
    return git.run(
            worktree,
            List.of("git", "merge-base", remote.track(remote.branchOf(baseBranch)), "HEAD"))
        .expectSuccess("git merge-base in " + worktree)
        .stdout()
        .strip();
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
