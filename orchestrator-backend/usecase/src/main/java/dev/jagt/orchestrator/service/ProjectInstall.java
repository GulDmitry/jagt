package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.host.layout.MarkerPaths;
import dev.jagt.orchestrator.port.reach.CredentialRejection;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.git.RepositoryReads;
import dev.jagt.orchestrator.service.log.KeptRecords;
import dev.jagt.orchestrator.service.worktree.WorktreeFiles;
import dev.jagt.orchestrator.task.observe.Writing;
import dev.jagt.orchestrator.task.repo.NewRepo;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.locks.ReentrantLock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * A project's dependencies, installed once in its own checkout for each commit its base branch
 * reaches and cloned into every new worktree. A registry that refuses the credential is a lost
 * reach of the project, never a stop of the start. The commit each project last installed on is
 * kept in {@code installed-<project>} beside the state file.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ProjectInstall {

  static final String DRIVER = "install";
  static final String HOST = "registry";

  private final RepositoryReads reads;
  private final Processes processes;
  private final MarkerPaths markers;
  private final Reach reach;
  private final ConcurrentMap<String, ReentrantLock> locks = new ConcurrentHashMap<>();

  /**
   * Runs the install where owed, then clones the folders it filled into {@code repo}'s worktree.
   */
  public void intoWorktree(NewRepo repo) {
    if (repo.config().installCommand().isEmpty()) {
      return;
    }
    ReentrantLock lock = locks.computeIfAbsent(repo.project(), _ -> new ReentrantLock());
    lock.lock();
    try {
      if (installed(repo)) {
        WorktreeFiles.cloneFolders(
            repo.projectPath(), repo.worktreePath(), repo.config().installFolders());
      }
    } finally {
      lock.unlock();
    }
  }

  private boolean installed(NewRepo repo) {
    String base = reads.baseCommit(repo.projectPath(), repo.baseBranch());
    Path mark = markers.beside("installed-" + repo.project());
    if (base.equals(stored(mark))) {
      return true;
    }
    Processes.Result result = run(repo);
    if (result.exitCode() == 0) {
      remember(mark, base);
      reach.reached(repo.project(), DRIVER, HOST);
      return true;
    }
    String tail = BuildOutput.tail(result);
    if (CredentialRejection.inBuildLog(result.stdout() + "\n" + result.stderr())) {
      log.atWarn()
          .setMessage("project install refused")
          .addKeyValue("project", repo.project())
          .addKeyValue("cause", OneLine.clipped(tail))
          .addKeyValue("effect", "no dependency folder cloned, the start goes on")
          .log();
      reach.marked(
          new ReachLost(
                  DRIVER,
                  HOST,
                  List.of(),
                  "the package registry refused the credential the install command reads")
              .withProject(repo.project())
              .withNeed(ReachNeed.OPTIONAL));
      return false;
    }
    throw new SetupFailed(
        "[" + repo.project() + "] installCommand exited " + result.exitCode() + "\n" + tail);
  }

  private Processes.Result run(NewRepo repo) {
    try {
      return processes.run(
          repo.projectPath(),
          repo.config().setupTimeoutOrDefault(),
          repo.config().installCommand());
    } catch (IllegalStateException e) {
      throw new SetupFailed(
          "["
              + repo.project()
              + "] installCommand did not finish: "
              + OneLine.clipped(e.getMessage()),
          e);
    }
  }

  private static String stored(Path mark) {
    try {
      return Files.readString(mark).trim();
    } catch (IOException e) {
      log.atDebug()
          .setMessage("install mark unread")
          .addKeyValue("file", mark)
          .addKeyValue("cause", Causes.of(e))
          .log();
      return "";
    }
  }

  private static void remember(Path mark, String base) {
    if (KeptRecords.write(mark, base) instanceof Writing.Unwritten(String cause)) {
      log.atWarn()
          .setMessage("install mark unwritten")
          .addKeyValue("file", mark)
          .addKeyValue("cause", cause)
          .addKeyValue("effect", "install runs again")
          .log();
    }
  }
}
