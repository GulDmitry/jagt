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
import dev.jagt.orchestrator.task.session.Session;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SessionActivityTest {

  @TempDir private Path root;

  private StateService state;
  private SessionActivity activity;
  private TaskState idleInProgress;
  private final ConfigService config = mock(ConfigService.class, RETURNS_DEEP_STUBS);
  private final AgentRoles roles = mock(AgentRoles.class, RETURNS_DEEP_STUBS);
  private final AgentWindows windows = mock(AgentWindows.class);
  private final DraftReads drafts = mock(DraftReads.class);

  @BeforeEach
  void wiresActivityOverAnEmptyState() {
    state = stateService().withRoot(root).build();
    when(config.load().agent().cacheLifetimeOrDefault()).thenReturn(Duration.ofHours(1));
    activity =
        new SessionActivity(
            config, state, new SessionRoles(roles, new CliDrivers(List.of())), windows, drafts);
    idleInProgress =
        TaskStateBuilder.of("proj", root.toString(), TaskStatus.IN_PROGRESS)
            .build()
            .withWork(w ->
                w.withSession(
                    Session.defaults()
                        .withHalt(new Session.Halt(Session.Halt.Kind.IDLE, 5_000, null))));
  }

  @ParameterizedTest
  @CsvSource({"true, true", "false, false"})
  void readsTaskColdOnlyWhenItsSessionIdledPastTheCacheLifetime(
      boolean pastLifetime, boolean cold) {
    state.putTask("ABC-1", idleInProgress);
    when(roles.transcript().pastCacheLifetime(5_000L, Duration.ofHours(1)))
        .thenReturn(pastLifetime);

    assertThat(activity.cold("ABC-1")).isEqualTo(cold);
  }

  @Test
  void namesTheContextThresholdInTheHandOver() {
    when(config.load().agent().contextLimitOrDefault()).thenReturn(120_000);

    assertThat(activity.handOverClause(FreshReason.CONTEXT_LIMIT)).contains("120000 tokens");
  }

  @ParameterizedTest
  @CsvSource({"PT1H, 1h", "PT2H, 2h", "PT1H30M, 90 min"})
  void namesTheIdleThresholdInTheHandOver(Duration lifetime, String named) {
    when(config.load().agent().cacheLifetimeOrDefault()).thenReturn(lifetime);

    assertThat(activity.handOverClause(FreshReason.COLD_PROMPT))
        .isEqualTo("this one stood idle for over " + named + ", so its cache had expired");
  }

  @Test
  void saysTheHumanIsComposingWhereTheTaskWindowHoldsDraft() {
    when(windows.session("ABC-1")).thenReturn("jagt");
    when(drafts.draftScreen("jagt", "ABC-1")).thenReturn(Optional.of("> half a line"));

    assertThat(activity.composing("ABC-1")).isTrue();
  }

  @Test
  void saysTheHumanIsNotComposingWhereTheTaskWindowHoldsNoDraft() {
    when(windows.session("ABC-1")).thenReturn("jagt");
    when(drafts.draftScreen("jagt", "ABC-1")).thenReturn(Optional.empty());

    assertThat(activity.composing("ABC-1")).isFalse();
  }
}
