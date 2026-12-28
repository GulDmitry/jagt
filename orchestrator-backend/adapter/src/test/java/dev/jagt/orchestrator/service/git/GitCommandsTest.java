package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.repo.Remote;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitCommandsTest {

  @Test
  void letsSecondCallerIntoRepositoryOnceTheFirstActionReturned(@TempDir Path repo) {
    GitCommands git =
        new GitCommands(
            mock(Processes.class),
            _ -> Optional.empty(),
            new TransportReach(new ReachLedger(), mock(Processes.class)));
    git.locked(repo, () -> "first");

    String answered = git.locked(repo, () -> "second");

    assertThat(answered).isEqualTo("second");
  }

  @Test
  void losesTheHostsReachWhenTheBranchFetchCannotReadFromTheRemote(@TempDir Path repo) {
    Processes processes = mock(Processes.class);
    when(processes.run(any(), any(Duration.class), anyList()))
        .thenReturn(
            new Processes.Result(
                128,
                "",
                "remote: Internal API unreachable\nfatal: Could not read from remote repository."))
        .thenReturn(new Processes.Result(0, "https://git.example.test/team/app.git\n", ""));
    ReachLedger ledger = new ReachLedger();
    GitCommands git =
        new GitCommands(processes, _ -> Optional.empty(), new TransportReach(ledger, processes));

    Processes.Result fetched = git.fetchBranch(Remote.ORIGIN, repo, "dev");

    assertThat(fetched.exitCode()).isEqualTo(128);
    assertThat(ledger.standing()).extracting(ReachLost::host).containsExactly("git.example.test");
  }
}
