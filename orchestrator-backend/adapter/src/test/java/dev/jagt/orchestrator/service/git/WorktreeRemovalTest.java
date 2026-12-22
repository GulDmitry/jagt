package dev.jagt.orchestrator.service.git;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.adapter.worktree.NoWorktreeContainers;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.worktree.WorktreeProcesses;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorktreeRemovalTest {

  @Test
  void killsTheProcessesRootedInDirectoryOnEveryOfFourPassesWhenItWillNotGo(@TempDir Path root)
      throws Exception {
    Path dir = Files.createDirectories(root.resolve("held"));
    Files.writeString(dir.resolve("kept.txt"), "held by a process");
    Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("r-xr-xr-x"));
    WorktreeProcesses reaper = mock(WorktreeProcesses.class);
    WorktreeRemoval removal =
        new WorktreeRemoval(
            new GitCommands(
                mock(Processes.class),
                _ -> java.util.Optional.empty(),
                new TransportReach(new ReachLedger(), mock(Processes.class))),
            reaper,
            new NoWorktreeContainers());

    removal.forceDeleteDir(dir);

    verify(reaper, times(4)).reap(dir);
  }
}
