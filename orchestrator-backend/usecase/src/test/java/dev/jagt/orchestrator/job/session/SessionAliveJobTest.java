package dev.jagt.orchestrator.job.session;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.AgentPresence;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.testing.FakeJobFaults;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionAliveJobTest {

  @TempDir private Path root;
  private final AgentPresence agents = mock(AgentPresence.class);
  private StalledStepWorldModel world;

  @BeforeEach
  void taskStoppedBecauseItsStepNeverLanded() {
    world = new StalledStepWorldModel(root);
  }

  @Test
  void endsStopForStepThatNeverLandedOnceTheSessionsWindowRunsAgain() {
    when(agents.agentLive("ABC-42")).thenReturn(true);

    new SessionAliveJob(agents, world.getEndings(), new FakeJobFaults())
        .runOn(world.getState().tasks());

    assertThat(world.getStops().stopped("ABC-42")).isFalse();
  }

  @Test
  void keepsStopForStepThatNeverLandedWhileTheSessionsWindowIsNotRunning() {
    when(agents.agentLive("ABC-42")).thenReturn(false);

    new SessionAliveJob(agents, world.getEndings(), new FakeJobFaults())
        .runOn(world.getState().tasks());

    assertThat(world.getStops().stopped("ABC-42")).isTrue();
  }

  @Test
  void reportsAsItsJobsFailureLookThatFailed() {
    when(agents.agentLive("ABC-42")).thenThrow(new PortFailure("tmux crashed"));
    FakeJobFaults faults = new FakeJobFaults();

    new SessionAliveJob(agents, world.getEndings(), faults).runOn(world.getState().tasks());

    assertThat(faults.causes()).containsExactly("tmux crashed");
  }

  @Test
  void keepsStopForStepThatNeverLandedWhileTheSessionsWindowCannotBeRead() {
    when(agents.agentLive("ABC-42")).thenThrow(new AgentPresence.Unread("tmux timed out"));

    new SessionAliveJob(agents, world.getEndings(), new FakeJobFaults())
        .runOn(world.getState().tasks());

    assertThat(world.getStops().stopped("ABC-42")).isTrue();
  }
}
