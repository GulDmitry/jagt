package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.Arbiter;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.StepBeat;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ReconcilerVerificationTest {

  private final TaskChart chart = new TaskChart(Composition.builtIn());
  private final Budgets budgets = Budgets.uniform(Duration.ofMinutes(1));
  private final TaskState started =
      VerificationBeat.started(TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build(), 0);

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
        new FakeReducingStore(chart, VerificationBeat.started(started, 30_000));
    Reconciliations reconciliations =
        new Reconciliations(store, Clock.fixed(Instant.ofEpochMilli(60_000), ZoneOffset.UTC));

    Decision decided =
        reconciliations.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();

    assertThat(decided).isEqualTo(new Decision.Stay());
  }

  @Test
  @Tag("scenario:cold-prompts/a-hand-back-waiting-on-its-verification")
  void sessionIdlePastItsTurnDeadlineIsLeftAloneWhileItsVerificationRuns() {
    TaskState idleSession =
        VerificationBeat.started(started, 30_000)
            .withStanding(s -> s.withBeat("SESSION_TURN", new StepBeat(0, 0, 1, 0, "0")));
    FakeReducingStore store = new FakeReducingStore(chart, idleSession);
    Reconciliations reconciliations =
        new Reconciliations(store, Clock.fixed(Instant.ofEpochMilli(60_000), ZoneOffset.UTC));

    Decision decided =
        reconciliations.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();

    assertThat(decided).isEqualTo(new Decision.Stay());
  }

  @Test
  void failureRepeatingTheOneRelayedIsRepeatedWhereTheVerificationStillStands() {
    FakeReducingStore store = new FakeReducingStore(chart, VerificationBeat.repeated(started));
    Reconciliations reconciliations =
        new Reconciliations(store, Clock.fixed(Instant.ofEpochMilli(1_000), ZoneOffset.UTC));

    Decision decided =
        reconciliations.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();

    assertThat(decided).isEqualTo(new Decision.Repeat(new ProgressStep.Verifying()));
  }

  @Test
  void verificationWithNoBeatYetIsLeftToItsStartAndNotRepeated() {
    TaskState unstarted = TaskStateBuilder.of("proj", "/wt", TaskStatus.VERIFYING).build();
    FakeReducingStore store = new FakeReducingStore(chart, unstarted);
    Reconciliations reconciliations =
        new Reconciliations(store, Clock.fixed(Instant.ofEpochMilli(600_000), ZoneOffset.UTC));

    Decision decided =
        reconciliations.reconcile("ABC-42", budgets, Arbiter.Profile.OFF, () -> false).decision();

    assertThat(decided).isEqualTo(new Decision.Stay());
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
