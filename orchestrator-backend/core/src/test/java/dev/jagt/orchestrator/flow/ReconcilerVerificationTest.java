package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ReconcilerVerificationTest {

  private final TaskChart chart = new TaskChart(Composition.builtIn());
  private final TaskReducer reducer = new TaskReducer(chart, _ -> {}, _ -> {});
  private final Budgets budgets = Budgets.uniform(Duration.ofMinutes(1));
  private final TaskState started =
      reducer
          .standing()
          .verificationStarted(TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), 0);

  @Test
  void verificationSilentTwiceHandsBackToTheHumanAsVerifiedLand() {
    FakeReducingStore store = new FakeReducingStore(chart, started);
    Reconciliations first =
        new Reconciliations(store, Clock.fixed(Instant.ofEpochMilli(60_000), ZoneOffset.UTC));
    Reconciliations second =
        new Reconciliations(store, Clock.fixed(Instant.ofEpochMilli(120_000), ZoneOffset.UTC));

    Decision retried =
        first.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();
    Decision handedBack =
        second.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();

    assertThat(retried).isEqualTo(new Decision.Retry(new ProgressStep.Verifying()));
    assertThat(handedBack)
        .isEqualTo(new Decision.Land(new ProgressStep.Verifying(), new TaskMove.Verified(true)));
  }

  @Test
  void verificationRunStartedWithinItsDeadlineWaits() {
    FakeReducingStore store =
        new FakeReducingStore(chart, reducer.standing().verificationStarted(started, 30_000));
    Reconciliations reconciliations =
        new Reconciliations(store, Clock.fixed(Instant.ofEpochMilli(60_000), ZoneOffset.UTC));

    Decision decided =
        reconciliations.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();

    assertThat(decided).isEqualTo(new Decision.Stay());
  }

  @Test
  void failureRepeatingTheOneRelayedIsRepeatedWhereTheVerificationStillStands() {
    FakeReducingStore store =
        new FakeReducingStore(chart, reducer.standing().verificationRepeated(started));
    Reconciliations reconciliations =
        new Reconciliations(store, Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC));

    Decision decided =
        reconciliations.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();

    assertThat(decided).isEqualTo(new Decision.Repeat(new ProgressStep.Verifying()));
  }

  @Test
  void beatOfEarlierStayAtVerifyingIsNotRead() {
    TaskState earlier =
        started
            .withStanding(s -> s.withStatus(TaskStatus.IN_PROGRESS, null, false, 100))
            .withStanding(s -> s.withStatus(TaskStatus.VERIFYING, null, false, 200));
    FakeReducingStore store = new FakeReducingStore(chart, earlier);
    Reconciliations reconciliations =
        new Reconciliations(store, Clock.fixed(Instant.ofEpochMilli(600_000), ZoneOffset.UTC));

    Decision decided =
        reconciliations.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();

    assertThat(decided).isEqualTo(new Decision.Stay());
  }
}
