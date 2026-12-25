package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestSessionWorldBuilder.sessionWorld;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.LaunchMode;
import dev.jagt.orchestrator.port.agent.Rung;
import dev.jagt.orchestrator.port.terminal.WindowScreen;
import dev.jagt.orchestrator.service.relay.SessionRelay;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FreshStartsUnreadableRecordTest {

  @TempDir private Path root;

  private final SessionHostModel host = SessionHostModel.claude();
  private SessionRelay relay;

  @BeforeEach
  void aReviewPendingTaskWhoseAgentWindowRuns() throws Exception {
    StateService state = stateService().withRoot(root).build();
    relay = sessionWorld().withRoot(root).build(state, host).relay();
    state.putTask(
        "ABC-1",
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.REVIEW_PENDING)
            .build()
            .withWork(w -> w.withSession(Session.defaults().withMovedAt(5_000))));
    when(host.screen().taskWindowState("jagt", "ABC-1"))
        .thenReturn(WindowScreen.WindowState.AGENT_RUNNING);
    when(host.screen().screenOf("jagt", "ABC-1")).thenReturn(Optional.of("typed"));
    when(host.roles().transcript().pastCacheLifetime(5_000L, Duration.ofHours(1))).thenReturn(true);
  }

  @Test
  @Tag("scenario:principles/a-session-record-that-cannot-be-read")
  void freshStartDoesNotWaitOnSessionRecordItCannotRead() {
    when(host.roles().transcript().humanExchangeOpen(root, Set.of(AgentWindows.NUDGE)))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    relay.relayFresh("ABC-1", "Review round for http://mr/1.");

    verify(host.tasks())
        .openTaskWindow("jagt", "jagt", "ABC-1", null, root, LaunchMode.WORK, Rung.none());
  }
}
