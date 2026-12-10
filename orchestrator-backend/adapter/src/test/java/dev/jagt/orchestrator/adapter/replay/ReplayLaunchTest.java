package dev.jagt.orchestrator.adapter.replay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ReplayLaunchTest {

  @Test
  void replayedSessionsWindowIdlesAndTellsTheReplayItLaunched() {
    ReplaySessions sessions = mock(ReplaySessions.class);
    Path worktree = Path.of("/work/ABC-1");

    String command = new ReplayLaunch(sessions).launchCommand(worktree, LaunchMode.WORK);

    assertThat(command).isEqualTo("exec cat >/dev/null");
    verify(sessions).launched(worktree);
  }
}
