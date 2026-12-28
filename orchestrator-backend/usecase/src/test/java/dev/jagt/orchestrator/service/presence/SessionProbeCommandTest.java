package dev.jagt.orchestrator.service.presence;

import static dev.jagt.orchestrator.service.presence.TestSessionProbeBuilder.sessionProbe;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.flow.session.SessionSign;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionScreens;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("scenario:session-host/a-long-command")
class SessionProbeCommandTest {

  private final SessionScreens running = mock(SessionScreens.class);
  private final Session.Command make = new Session.Command("make", 7_000);

  @BeforeEach
  void everyWindowRunsAnAgent() {
    when(running.windowState(anyString()))
        .thenReturn(new Reading.Read<>(WindowScreen.WindowState.AGENT_RUNNING));
    when(running.printedAt(anyString())).thenReturn(new Reading.Gone<>());
  }

  @Test
  void carriesTheCommandTheAgentRunsSinceItsLastSignWithTheHangCeiling() {
    ConfigService config = mock(ConfigService.class);
    when(config.load()).thenReturn(ConfigFile.defaults());
    when(running.agentCommand("ABC-1", 9_000_000L)).thenReturn(new Reading.Read<>(make));
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .standing(sb -> sb.lastActiveAt(9_000_000L))
            .build()
            .withWork(w -> w.withSession(Session.defaults().withWorkStartedAt(8_000_000L)));
    SessionProbe probe = sessionProbe().build(config, running, mock(DowntimeRecord.class));

    assertThat(probe.read("ABC-1", task, 300_000, 10_000_000).running())
        .isEqualTo(new SessionSign.Read.Running(make, 3_600_000));
  }

  @Test
  void asksNoCommandOfSessionWhoseFirstTurnHasNotBegun() {
    TaskState task = TaskStateBuilder.of("proj", "/wt", TaskStatus.NEW).build();
    SessionProbe probe =
        sessionProbe().build(mock(ConfigService.class), running, mock(DowntimeRecord.class));

    assertThat(probe.read("ABC-1", task, 300_000, 10_000_000).running()).isNull();
    verify(running, never()).agentCommand(anyString(), anyLong());
  }

  @Test
  void readsNoCommandWhereTheProcessTreeCannotBeRead() {
    when(running.agentCommand(anyString(), anyLong()))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));
    TaskState task =
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w -> w.withSession(Session.defaults().withWorkStartedAt(8_000_000L)));
    SessionProbe probe =
        sessionProbe().build(mock(ConfigService.class), running, mock(DowntimeRecord.class));

    assertThat(probe.read("ABC-1", task, 300_000, 10_000_000).running()).isNull();
  }
}
