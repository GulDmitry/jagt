package dev.jagt.orchestrator.job.housekeeping;

import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.job.BackgroundJob;
import dev.jagt.orchestrator.job.JobOutcome;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.service.git.Orphan;
import dev.jagt.orchestrator.service.git.OrphanScan;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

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
  private final HuskSweep husks;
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
  public JobOutcome run() {
    List<Orphan> left = orphanScan.scan().stream().filter(orphan -> !husks.sweep(orphan)).toList();
    if (left.isEmpty()) {
      return JobOutcome.ran();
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
    return JobOutcome.ran();
  }
}
