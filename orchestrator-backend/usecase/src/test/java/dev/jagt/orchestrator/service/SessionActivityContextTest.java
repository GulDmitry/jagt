package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.session.AgentRoles;
import dev.jagt.orchestrator.service.session.CliDrivers;
import dev.jagt.orchestrator.service.session.SessionRoles;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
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

  @BeforeEach
  void wiresActivityOverAnEmptyState() {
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
    when(roles.transcript().lastContextTokens(root)).thenReturn(OptionalLong.of(context));

    Optional<FreshReason> reason = activity.freshReason(inProgress);

    assertThat(reason.map(FreshReason::name).orElse("NONE")).isEqualTo(expected);
  }

  @Test
  void keepsFreshSessionsFirstPromptWhereTheReplacedSessionsLogIsOverTheLimit() {
    Path freshLog = root.resolve("fresh.jsonl");
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(roles.transcript().lastContextTokens(root)).thenReturn(OptionalLong.of(900_000));
    when(roles.transcript().contextTokensOf(freshLog)).thenReturn(OptionalLong.empty());

    assertThat(activity.freshReason(inProgress, Optional.of(freshLog))).isEmpty();
  }

  @Test
  void sendsPromptToFreshSessionWhereTheSessionThatSentItPassedTheContextLimit() {
    Path oldLog = root.resolve("old.jsonl");
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(roles.transcript().contextTokensOf(oldLog)).thenReturn(OptionalLong.of(150_001));

    assertThat(activity.freshReason(inProgress, Optional.of(oldLog)))
        .contains(FreshReason.CONTEXT_LIMIT);
  }

  @Test
  void relaysNothingForContextSizeWhereTheLimitIsZero() {
    when(config.load().agent().contextLimitOrDefault()).thenReturn(0);
    when(roles.transcript().lastContextTokens(root)).thenReturn(OptionalLong.of(900_000));

    assertThat(activity.freshReason(inProgress)).isEmpty();
  }

  @Test
  void relaysNothingWhereTheSessionsContextIsUnread() {
    when(config.load().agent().contextLimitOrDefault()).thenReturn(150_000);
    when(roles.transcript().lastContextTokens(root)).thenReturn(OptionalLong.empty());

    assertThat(activity.freshReason(inProgress)).isEmpty();
  }
}
