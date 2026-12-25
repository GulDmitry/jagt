package dev.jagt.orchestrator.job.housekeeping;

import dev.jagt.orchestrator.service.git.Orphan;
import java.io.IOException;
import java.nio.file.Files;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;

/**
 * Deletes a husk: no checkout and no copied secret. A worktree is removed by a forced {@code git
 * worktree remove}, so whatever lies there later was written by a process still running in it.
 */
@Service
@Slf4j
public class HuskSweep {

  /**
   * Whether the orphan was a husk and is gone; one that cannot be deleted is reported as an orphan.
   */
  boolean sweep(Orphan orphan) {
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
