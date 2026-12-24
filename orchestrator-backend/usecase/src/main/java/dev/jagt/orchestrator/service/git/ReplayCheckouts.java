package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A past commit of a configured project, cut detached into a throwaway checkout with given files
 * written over it, where a command is run; the human's checkout and every branch stay as they are.
 */
@Component
@RequiredArgsConstructor
public class ReplayCheckouts {

  private final GitCommands git;
  private final WorktreeRemoval removal;
  private final Processes processes;

  /**
   * The commit the project's base branch and {@code commit} last shared, after a fetch; a {@link
   * dev.jagt.orchestrator.port.PortFailure} where git cannot say.
   */
  public String baseOf(ProjectConfig project, String commit) {
    Path repository = Path.of(project.path());
    Remote remote = git.remote(repository);
    return git.locked(
        repository,
        () -> {
          git.fetchPruning(remote, repository).expectSuccess("git fetch in " + repository);
          return git.run(
                  repository,
                  List.of("git", "merge-base", remote.track(project.baseBranchName()), commit))
              .expectSuccess("git merge-base " + commit)
              .stdout()
              .trim();
        });
  }

  /** What changed from {@code base} to {@code commit}, cut at {@code maxChars}. */
  public String diff(ProjectConfig project, String base, String commit, int maxChars) {
    String whole =
        git.run(Path.of(project.path()), List.of("git", "diff", base + ".." + commit))
            .expectSuccess("git diff " + base + ".." + commit)
            .stdout();
    return whole.length() <= maxChars ? whole : whole.substring(0, maxChars);
  }

  /** What {@code command} said in {@code checkout} cut at {@code commit} with {@code files}. */
  public Processes.Result run(
      ProjectConfig project,
      String commit,
      Map<String, String> files,
      Path checkout,
      Duration timeout,
      List<String> command) {
    Path repository = Path.of(project.path());
    GivenFiles given = new GivenFiles(files);
    git.locked(
        repository,
        () -> {
          removal.clearWorktreePath(repository, checkout);
          git.run(
                  repository,
                  List.of("git", "worktree", "add", "--detach", checkout.toString(), commit))
              .expectSuccess("git worktree add in " + checkout);
        });
    try {
      given.writeInto(checkout);
      return processes.run(checkout, timeout, command);
    } finally {
      git.locked(repository, () -> removal.removeWorktree(repository, checkout));
    }
  }
}
