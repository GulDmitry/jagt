package dev.jagt.orchestrator.service;

import static dev.jagt.orchestrator.service.TestStateServiceBuilder.stateService;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.plan.PartRun;
import dev.jagt.orchestrator.testing.FakeClock;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PartFreshStartsTest {

  private static final String CONTEXT = FreshReason.CONTEXT_LIMIT.cause();

  @TempDir private Path root;

  private final ConfigService config = mock(ConfigService.class, RETURNS_DEEP_STUBS);
  private final FakeClock clock = new FakeClock();
  private StateService state;
  private PartFreshStarts starts;

  @BeforeEach
  void wiresPartsOverTaskWithTwoPartsAndCapOfTwo() {
    state = stateService().withRoot(root).build();
    state.putTask(
        "ABC-42",
        TaskStateBuilder.of("proj", "/wt", TaskStatus.IN_PROGRESS)
            .build()
            .withGate(g ->
                g.withParts(
                    List.of(
                        PartRun.declared("p1", "proj", "the endpoint", List.of()),
                        PartRun.declared("p2", "proj", "the page", List.of())))));
    when(config.load().agent().freshStartCapOrDefault()).thenReturn(2);
    starts = new PartFreshStarts(config, clock, state);
  }

  @Test
  void asksTheHumanNamingPartAndCountWhereItsCapIsReached() {
    starts.admit("ABC-42", "p1", CONTEXT);
    clock.advance(Duration.ofMinutes(2));
    starts.admit("ABC-42", "p1", CONTEXT);
    clock.advance(Duration.ofMinutes(2));

    FreshStartBudget.Verdict verdict = starts.admit("ABC-42", "p1", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.CAPPED);
    assertThat(state.task("ABC-42").orElseThrow().gate().parts())
        .extracting(PartRun::asks)
        .satisfiesExactly(
            asks -> assertThat(asks).contains("part p1").contains("3 times").contains("cap is 2"),
            asks -> assertThat(asks).isNull());
  }

  @Test
  void leavesTheOtherPartAndTheTaskGoingWherePartIsCapped() {
    starts.admit("ABC-42", "p1", CONTEXT);
    clock.advance(Duration.ofMinutes(2));
    starts.admit("ABC-42", "p1", CONTEXT);
    clock.advance(Duration.ofMinutes(2));
    starts.admit("ABC-42", "p1", CONTEXT);

    FreshStartBudget.Verdict verdict = starts.admit("ABC-42", "p2", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.OPEN);
    assertThat(state.task("ABC-42").orElseThrow().gate().parts())
        .extracting(PartRun::asks)
        .last()
        .isNull();
    assertThat(state.task("ABC-42").orElseThrow().standing().owedStops()).isEmpty();
  }

  @Test
  void countsEachPartApartFromTheOther() {
    starts.admit("ABC-42", "p1", CONTEXT);
    clock.advance(Duration.ofMinutes(2));
    starts.admit("ABC-42", "p1", CONTEXT);

    assertThat(state.task("ABC-42").orElseThrow().gate().parts())
        .extracting(PartRun::freshStarts)
        .containsExactly(2, 0);
  }

  @Test
  void withholdsSecondStartOfPartLessThanMinuteAfterFirst() {
    starts.admit("ABC-42", "p1", CONTEXT);
    clock.advance(Duration.ofSeconds(30));

    FreshStartBudget.Verdict verdict = starts.admit("ABC-42", "p1", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.TOO_SOON);
  }

  @Test
  void admitsSecondStartOfPartExactlyMinuteAfterFirst() {
    starts.admit("ABC-42", "p1", CONTEXT);
    clock.advance(Duration.ofMinutes(1));

    FreshStartBudget.Verdict verdict = starts.admit("ABC-42", "p1", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.OPEN);
  }

  @Test
  void admitsPartRightAfterTheOtherPartStarted() {
    starts.admit("ABC-42", "p1", CONTEXT);

    FreshStartBudget.Verdict verdict = starts.admit("ABC-42", "p2", CONTEXT);

    assertThat(verdict).isEqualTo(FreshStartBudget.Verdict.OPEN);
  }

  @Test
  void countsStartsOfTheContextLimitAlone() {
    starts.admit("ABC-42", "p1", FreshReason.IDLE_PAST_CACHE.cause());
    starts.admit("ABC-42", "p1", FreshReason.IDLE_PAST_CACHE.cause());

    assertThat(state.task("ABC-42").orElseThrow().gate().parts())
        .extracting(PartRun::freshStarts)
        .containsExactly(0, 0);
  }
}
