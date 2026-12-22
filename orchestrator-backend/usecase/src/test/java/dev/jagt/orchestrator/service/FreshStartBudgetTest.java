package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestFreshStartBudgetBuilder.freshStartBudget;
import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.stop.TaskStop;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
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
