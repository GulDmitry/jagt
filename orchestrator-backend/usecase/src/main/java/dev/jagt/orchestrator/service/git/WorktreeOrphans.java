package dev.jagt.orchestrator.service.git;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;

/**
 * The worktree directories no task owns, deleted one at a time by name. An orphan can hold
 * uncommitted work AND copies of gitignored secrets.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorktreeOrphans {

  private final ConfigService configService;
  private final GitCommands git;
  private final OrphanScan scan;
  private final OrphanFolders folders;

  /** Deletes the one orphan directory called {@code name}; any other path is refused. */
  public String delete(String name) {
    Orphan orphan =
        scan.scan().stream()
            .filter(found -> found.name().equals(name))
            .findFirst()
            .orElseThrow(() ->
                new IllegalArgumentException(
                    "no orphaned worktree called " + name + " — `worktrees` lists them"));
    try {
      ProjectConfig project = configService.load().projects().get(orphan.projectKey());
      Path repository = project == null ? null : Path.of(project.path());
      if (repository != null && registeredIn(repository, orphan.path())) {
        String said = removeRegistered(repository, orphan.path());
        folders.shelveTaskFolderOf(orphan);
        return said;
      }
      FileSystemUtils.deleteRecursively(orphan.path());
    } catch (IOException e) {
      log.atWarn()
          .setMessage("worktree delete failed")
          .addKeyValue("path", orphan.path())
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "the directory stays")
          .log();
      return "could not delete " + orphan.path() + ": " + e;
    }
    log.atInfo().setMessage("worktree deleted").addKeyValue("path", orphan.path()).log();
    folders.shelveTaskFolderOf(orphan);
    return "deleted " + orphan.path();
  }

  private boolean registeredIn(Path repository, Path directory) {
    Processes.Result listing =
        git.run(repository, List.of("git", "worktree", "list", "--porcelain"));
    return listing.exitCode() == 0
        && listing
            .stdout()
            .lines()
            .filter(line -> line.startsWith("worktree "))
            .map(line -> Path.of(line.substring("worktree ".length())))
            .anyMatch(listed -> Directories.sameDirectory(listed, directory));
  }

  private String removeRegistered(Path repository, Path directory) {
    Processes.Result removal =
        git.run(repository, List.of("git", "worktree", "remove", "--force", directory.toString()));
    if (removal.exitCode() != 0) {
      log.atWarn()
          .setMessage("worktree remove failed")
          .addKeyValue("path", directory)
          .addKeyValue("cause", removal.stderr())
          .addKeyValue("effect", "the worktree stays")
          .log();
      return "could not remove " + directory + ": " + removal.stderr().strip();
    }
    log.atInfo().setMessage("worktree removed").addKeyValue("path", directory).log();
    return "deleted " + directory;
  }
}
