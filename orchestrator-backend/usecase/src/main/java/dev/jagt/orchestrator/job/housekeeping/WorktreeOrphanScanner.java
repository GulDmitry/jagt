package dev.jagt.orchestrator.job.housekeeping;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.git.Orphan;
import dev.jagt.orchestrator.service.git.OrphanScan;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;

/**
 * WARNS about worktree directories no task owns: an orphan can hold uncommitted work AND copies of
 * gitignored secrets. Each is reported with how many of those copies it still holds. The one it
 * deletes instead of reporting is a husk, whose checkout is already gone.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorktreeOrphanScanner implements BackgroundJob {
  private final OrphanScan orphanScan;
  private final Notifications notifications;

  @Override
  public String id() {
    return "orphanscan";
  }

  @Override
  public String describe() {
    return "delete jagt's own worktree residue, warn about the leftovers holding work or copied"
        + " secrets";
  }

  @Override
  public @Nullable Duration every() {
    return null;
  }

  /**
   * One WARN per leftover directory, plus a single desktop ping for whoever never opens the log.
   */
  @Override
  public void run() {
    List<Orphan> left = orphanScan.scan().stream().filter(orphan -> !sweep(orphan)).toList();
    if (left.isEmpty()) {
      return;
    }
    int secrets = left.stream().mapToInt(Orphan::secretFiles).sum();
    left.forEach(orphan ->
        log.atWarn()
            .setMessage("worktree orphaned")
            .addKeyValue("path", orphan.path())
            .addKeyValue("secrets", orphan.secretFiles())
            .addKeyValue("owner", "none")
            .log());
    notifications.send(
        Notification.housekeeping(
            Point.HOUSEKEEPING.id(),
            left.size() + " orphaned worktree(s)",
            secrets > 0
                ? secrets + " copied secret file(s) left on disk — `worktrees` lists them"
                : "left over from a crashed or abandoned task — `worktrees` lists them"));
  }

  /**
   * Deletes a husk: no checkout and no copied secret. A worktree is removed by a forced {@code git
   * worktree remove}, so whatever lies there later was written by a process still running in it.
   */
  private boolean sweep(Orphan orphan) {
    if (orphan.secretFiles() > 0 || Files.exists(orphan.path().resolve(".git"))) {
      return false;
    }
    try {
      FileSystemUtils.deleteRecursively(orphan.path());
      log.atInfo().setMessage("worktree husk deleted").addKeyValue("path", orphan.path()).log();
      return true;
    } catch (IOException e) {
      log.atWarn()
          .setMessage("worktree husk delete failed")
          .addKeyValue("path", orphan.path())
          .addKeyValue("cause", e.toString())
          .addKeyValue("effect", "reported as an orphan instead")
          .log();
      return false;
    }
  }
}
