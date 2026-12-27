package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestFreshStartBudgetBuilder.freshStartBudget;
import static dev.jagt.orchestrator.service.TestOwedStopsBuilder.owedStops;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static dev.jagt.orchestrator.task.turn.Turn.START_WAITS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.launch.StartGate;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FreshStartBudgetTest {

  private static final String CONTEXT = FreshReason.CONTEXT_LIMIT.cause();

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class, RETURNS_DEEP_STUBS);
  private final FakeClock clock = new FakeClock();
  private StateService state;
  private FreshStartBudget budget;

  @BeforeEach
  void wiresBudgetOverTaskWithCapOfTwo() {
    state = stateService().withRoot(root).build();
    state.putTask("ABC-42", TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS).build());
    when(config.load().agent().freshStartCapOrDefault()).thenReturn(2);
    budget = freshStartBudget().build(config, clock, state);
  }

  @Test
  @Tag("scenario:server-environment/a-start-waits-for-memory")
  void marksTheTaskWhileTheMemoryHasNoRoomAndClearsTheMarkOnceItHas() {
    StartGate headroom = mock(StartGate.class);
    FreshStartBudget held =
        new FreshStartBudget(config, clock, owedStops().build(state, clock), state, headroom);
    when(headroom.shortage())
        .thenReturn(Optional.of("waits for memory: 2048 MB"))
        .thenReturn(Optional.empty());

    held.shortage("ABC-42");
    String whileShort = state.task("ABC-42").orElseThrow().work().turnOrNone().mark(START_WAITS);
    held.shortage("ABC-42");

    assertThat(whileShort).isEqualTo("waits for memory: 2048 MB");
    assertThat(state.task("ABC-42").orElseThrow().work().turnOrNone().mark(START_WAITS)).isNull();
  }

  @Test
  void namesTheShortageOfMemoryForTaskTheStateDoesNotHold() {
    StartGate headroom = mock(StartGate.class);
    FreshStartBudget held =
        new FreshStartBudget(config, clock, owedStops().build(state, clock), state, headroom);
    when(headroom.shortage()).thenReturn(Optional.of("waits for memory: 2048 MB"));

    Optional<String> shortage = held.shortage("ABC-99");

    assertThat(shortage).contains("waits for memory: 2048 MB");
  }

  @Test
  void withholdsStartAndOwesStopNamingCountWhereCapIsReached() {
    budget.admit("ABC-42", CONTEXT);
    clock.advance(Duration.ofMinutes(2));
    budget.admit("ABC-42", CONTEXT);
    clock.advance(Duration.ofMinutes(2));

    FreshStartBudget.Verdict verdict = budget.admit("ABC-42", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.CAPPED);
    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops())
        .singleElement()
        .satisfies(stop -> {
          assertThat(stop.trigger()).isEqualTo(TaskStop.Trigger.FRESH_STARTS);
          assertThat(stop.evidence()).contains("2 sessions").contains("cap is 2");
        });
  }

  @Test
  void withholdsSecondStartLessThanMinuteAfterFirst() {
    budget.admit("ABC-42", CONTEXT);
    clock.advance(Duration.ofSeconds(30));

    FreshStartBudget.Verdict verdict = budget.admit("ABC-42", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.TOO_SOON);
    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops()).isEmpty();
  }

  @Test
  void countsStartsOfTheContextLimitAlone() {
    budget.admit("ABC-42", FreshReason.IDLE_PAST_CACHE.cause());
    budget.admit("ABC-42", FreshReason.IDLE_PAST_CACHE.cause());
    budget.admit("ABC-42", FreshReason.IDLE_PAST_CACHE.cause());

    FreshStartBudget.Verdict verdict = budget.admit("ABC-42", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.OPEN);
  }

  @Test
  void admitsSecondStartExactlyMinuteAfterFirst() {
    budget.admit("ABC-42", CONTEXT);
    clock.advance(Duration.ofMinutes(1));

    FreshStartBudget.Verdict verdict = budget.admit("ABC-42", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.OPEN);
  }

  @Test
  void answersTheReasonTheStartWaitsFor() {
    StartGate headroom = mock(StartGate.class);
    FreshStartBudget held =
        new FreshStartBudget(config, clock, owedStops().build(state, clock), state, headroom);
    when(headroom.shortage()).thenReturn(Optional.of("waits for memory: 2048 MB"));

    Optional<String> reason = held.shortage("ABC-42");

    assertThat(reason).contains("waits for memory: 2048 MB");
  }

  @Test
  void countsFromZeroAgainOnceTheStopIsOwed() {
    budget.admit("ABC-42", CONTEXT);
    clock.advance(Duration.ofMinutes(2));
    budget.admit("ABC-42", CONTEXT);
    clock.advance(Duration.ofMinutes(2));
    budget.admit("ABC-42", CONTEXT);
    clock.advance(Duration.ofMinutes(2));

    FreshStartBudget.Verdict verdict = budget.admit("ABC-42", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.OPEN);
  }
}
