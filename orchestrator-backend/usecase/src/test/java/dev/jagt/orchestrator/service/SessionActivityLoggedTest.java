package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.agent.role.AgentTranscript;
import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.session.CliDrivers;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SessionActivityLoggedTest {

  @TempDir private Path root;

  private StateService state;
  private SessionActivity activity;
  private TaskState inProgress;
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);
  private final AgentTranscript transcript = mock(AgentTranscript.class);

  @BeforeEach
  void wiresActivityOverAnEmptyState() {
    when(roles.transcript()).thenReturn(transcript);
    ConfigService config = mock(ConfigService.class, RETURNS_DEEP_STUBS);
    state = stateService().withRoot(root).build();
    when(config.load().agent().cacheLifetimeOrDefault()).thenReturn(Duration.ofHours(1));
    activity =
        new SessionActivity(
            config,
            state,
            new SessionRoles(roles, new CliDrivers(List.of())),
            mock(AgentWindows.class),
            mock(DraftReads.class));
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @Test
  void logWrittenAfterTheMomentReadsAsLoggedSince() throws Exception {
    Path log = Files.writeString(root.resolve("session.jsonl"), "{}\n");
    Files.setLastModifiedTime(log, FileTime.from(Instant.parse("2026-11-05T07:00:01Z")));
    state.putTask("ABC-1", inProgress);
    when(transcript.sessionLogOf(root)).thenReturn(new Reading.Read<>(log));

    boolean logged = activity.loggedSince("ABC-1", 1_793_862_000_000L);

    assertThat(logged).isTrue();
  }

  @Test
  void logWrittenExactlyAtTheMomentDoesNotReadAsLoggedSince() throws Exception {
    Path log = Files.writeString(root.resolve("session.jsonl"), "{}\n");
    Files.setLastModifiedTime(log, FileTime.from(Instant.parse("2026-11-05T07:00:00Z")));
    state.putTask("ABC-1", inProgress);
    when(transcript.sessionLogOf(root)).thenReturn(new Reading.Read<>(log));

    boolean logged = activity.loggedSince("ABC-1", 1_793_862_000_000L);

    assertThat(logged).isFalse();
  }

  @Test
  @Tag("scenario:principles/a-session-record-that-cannot-be-read")
  void logTheSearchOfWhichFailedDoesNotReadAsLoggedSince() {
    state.putTask("ABC-1", inProgress);
    when(transcript.sessionLogOf(root))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    boolean logged = activity.loggedSince("ABC-1", 1_793_862_000_000L);

    assertThat(logged).isFalse();
  }

  @Test
  void logLastWrittenBeforeTheMomentDoesNotReadAsLoggedSince() throws Exception {
    Path log = Files.writeString(root.resolve("session.jsonl"), "{}\n");
    Files.setLastModifiedTime(log, FileTime.from(Instant.parse("2026-11-05T06:59:59Z")));
    state.putTask("ABC-1", inProgress);
    when(transcript.sessionLogOf(root)).thenReturn(new Reading.Read<>(log));

    boolean logged = activity.loggedSince("ABC-1", 1_793_862_000_000L);

    assertThat(logged).isFalse();
  }
}
