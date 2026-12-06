package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.port.host.Processes;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GitCommandsTest {

  @Test
  void letsSecondCallerIntoRepositoryOnceTheFirstActionReturned(@TempDir Path repo) {
    GitCommands git = new GitCommands(mock(Processes.class), _ -> java.util.Optional.empty());
    git.locked(repo, () -> "first");

    String answered = git.locked(repo, () -> "second");

    assertThat(answered).isEqualTo("second");
  }
}
