package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Which files a worktree changed since its base, and how many lines of agent files it added. */
@Service
@RequiredArgsConstructor
public class ChangedFiles {

  private final GitCommands git;
  private final AgentFiles agentRuntime;
  private final DiffReads diffs;

  /**
   * Every path the worktree changed since it left its base, committed and not, a rename as both.
   */
  public List<String> changedPaths(Path projectPath, Path worktree, String baseBranch) {
    List<String> generated = WorktreeFiles.generated(agentRuntime);
    return git.locked(
        projectPath, () -> changedPathsOf(projectPath, worktree, baseBranch, generated));
  }

  private List<String> changedPathsOf(
      Path projectPath, Path worktree, String baseBranch, List<String> generated) {
    return Stream.of(
            List.of(
                "git",
                "diff",
                "--name-only",
                "--no-renames",
                "-z",
                diffs.mergeBase(projectPath, worktree, baseBranch)),
            List.of("git", "ls-files", "--others", "--exclude-standard", "-z"))
        .flatMap(command ->
            Arrays.stream(
                git.run(worktree, command)
                    .expectSuccess(command.get(1) + " in " + worktree)
                    .stdout()
                    .split("\0")))
        .filter(path -> !path.isEmpty() && !generated.contains(path))
        .distinct()
        .toList();
  }

  /**
   * Net lines the worktree added to the repository's agent files since it left its base, committed
   * and not: per file, added minus removed, never below zero, so a replaced line is an edit.
   */
  public int agentFileLinesAdded(Path projectPath, Path worktree, String baseBranch) {
    return git.locked(projectPath, () -> agentFileLines(projectPath, worktree, baseBranch));
  }

  private int agentFileLines(Path projectPath, Path worktree, String baseBranch) {
    List<String> command =
        new ArrayList<>(
            List.of(
                "git",
                "diff",
                "--numstat",
                diffs.mergeBase(projectPath, worktree, baseBranch),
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
  }
}
