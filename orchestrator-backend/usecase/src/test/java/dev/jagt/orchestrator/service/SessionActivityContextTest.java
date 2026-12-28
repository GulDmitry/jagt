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
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionActivityContextTest {

  @TempDir private Path root;

  private SessionActivity activity;
  private TaskState inProgress;
  private final ConfigService config = mock(ConfigService.class, RETURNS_DEEP_STUBS);
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);
  private final AgentTranscript transcript = mock(AgentTranscript.class);

  @BeforeEach
  void wiresActivityOverAnEmptyState() {
    when(roles.transcript()).thenReturn(transcript);
    when(config.load().agent().cacheLifetimeOrDefault()).thenReturn(Duration.ofHours(1));
    activity =
        new SessionActivity(
            config,
            stateService().withRoot(root).build(),
            new SessionRoles(roles, new CliDrivers(List.of())),
            mock(AgentWindows.class),
            mock(DraftReads.class));
    inProgress = TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS).build();
  }

  @ParameterizedTest
  @CsvSource({"150001, CONTEXT_LIMIT", "150000, NONE", "90000, NONE"})
  void sendsPromptToFreshSessionOnlyWhereTheLastCallPassedTheContextLimit(
      long context, String expected) {
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(transcript.lastContextTokens(root)).thenReturn(new Reading.Read<>(context));

    Optional<FreshReason> reason = activity.freshReason(inProgress);

    assertThat(reason.map(FreshReason::name).orElse("NONE")).isEqualTo(expected);
  }

  @Test
  void keepsFreshSessionsFirstPromptWhereTheReplacedSessionsLogIsOverTheLimit() {
    Path freshLog = root.resolve("fresh.jsonl");
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(transcript.lastContextTokens(root)).thenReturn(new Reading.Read<>(900_000L));
    when(transcript.contextTokensOf(freshLog)).thenReturn(new Reading.Gone<>());

    assertThat(activity.freshReason(inProgress, Optional.of(freshLog))).isEmpty();
  }

  @Test
  void sendsPromptToFreshSessionWhereTheSessionThatSentItPassedTheContextLimit() {
    Path oldLog = root.resolve("old.jsonl");
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(transcript.contextTokensOf(oldLog)).thenReturn(new Reading.Read<>(150_001L));

    assertThat(activity.freshReason(inProgress, Optional.of(oldLog)))
        .contains(FreshReason.CONTEXT_LIMIT);
  }

  @Test
  void relaysNothingForTheSendingSessionsContextWhereTheLimitIsZero() {
    Path hugeLog = root.resolve("huge.jsonl");
    when(config.load().agent().contextLimitOrDefault()).thenReturn(0);
    when(transcript.contextTokensOf(hugeLog)).thenReturn(new Reading.Read<>(900_000L));

    assertThat(activity.freshReason(inProgress, Optional.of(hugeLog))).isEmpty();
  }

  @Test
  void keepsPromptWhereTheSessionThatSentItHeldExactlyTheContextLimit() {
    Path atLimitLog = root.resolve("at-limit.jsonl");
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(transcript.contextTokensOf(atLimitLog)).thenReturn(new Reading.Read<>(150_000L));

    assertThat(activity.freshReason(inProgress, Optional.of(atLimitLog))).isEmpty();
  }

  @Test
  void keepsFreshSessionsFirstPromptWhereTheNamedLogFailedToRead() {
    Path brokenLog = root.resolve("broken.jsonl");
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(transcript.contextTokensOf(brokenLog))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    assertThat(activity.freshReason(inProgress, Optional.of(brokenLog))).isEmpty();
  }

  @Test
  void relaysNothingForContextSizeWhereTheLimitIsZero() {
    when(config.load().agent().contextLimitOrDefault()).thenReturn(0);
    when(transcript.lastContextTokens(root)).thenReturn(new Reading.Read<>(900_000L));

    assertThat(activity.freshReason(inProgress)).isEmpty();
  }

  @Test
  void relaysNothingWhereTheRuntimeSaysNoContext() {
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(transcript.lastContextTokens(root)).thenReturn(new Reading.Gone<>());

    assertThat(activity.freshReason(inProgress)).isEmpty();
  }

  @Test
  void relaysNothingWhereTheSessionsContextFailedToRead() {
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(transcript.lastContextTokens(root))
        .thenReturn(new Reading.Unreadable<>(Observation.Cause.FAILED));

    assertThat(activity.freshReason(inProgress)).isEmpty();
  }
}
