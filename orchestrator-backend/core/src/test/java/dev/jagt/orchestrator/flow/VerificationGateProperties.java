package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStatus;
import java.util.Optional;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Example;
import net.jqwik.api.ForAll;
import net.jqwik.api.GenerationMode;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.Tag;

@Tag("scenario:task-flow/a-verification-run")
class VerificationGateProperties {

  private static final TaskChart CHART = new TaskChart(Composition.builtIn());

  @Provide
  Arbitrary<TaskStatus> beforeVerification() {
    return Arbitraries.of(TaskStatus.NEW, TaskStatus.PLAN_PENDING, TaskStatus.IN_PROGRESS);
  }

  @Property(generation = GenerationMode.EXHAUSTIVE)
  void reportOwingVerificationNeverLandsPastVerifying(
      @ForAll("beforeVerification") TaskStatus from, @ForAll TaskStatus reported) {
    Optional<TaskStatus> landed = CHART.land(from, new TaskMove.Reported(reported, true));

    assertThat(landed)
        .isNotIn(
            Optional.of(TaskStatus.REVIEW_PENDING),
            Optional.of(TaskStatus.SHIPPING),
            Optional.of(TaskStatus.CI_POLLING),
            Optional.of(TaskStatus.CI_FAILED),
            Optional.of(TaskStatus.REVIEWED),
            Optional.of(TaskStatus.APPROVED),
            Optional.of(TaskStatus.DEPLOY_CONFLICT),
            Optional.of(TaskStatus.DEPLOYED),
            Optional.of(TaskStatus.REVERTED));
  }

  @Example
  void sessionShippingStraightFromWorkWaitsAtVerifying() {
    Optional<TaskStatus> landed =
        CHART.land(TaskStatus.IN_PROGRESS, new TaskMove.Reported(TaskStatus.CI_POLLING, true));

    assertThat(landed).contains(TaskStatus.VERIFYING);
  }

  @Example
  void projectOwingNoVerificationShipsStraightFromWork() {
    Optional<TaskStatus> landed =
        CHART.land(TaskStatus.IN_PROGRESS, new TaskMove.Reported(TaskStatus.CI_POLLING, false));

    assertThat(landed).contains(TaskStatus.CI_POLLING);
  }

  @Property(generation = GenerationMode.EXHAUSTIVE)
  void pushOwesVerificationBeforeTheCodeWheneverTheProjectOwesRun(
      @ForAll("beforeVerification") TaskStatus from) {
    assertThat(new ReportRules(CHART).pushOwesVerification(from, true)).isTrue();
  }

  @Example
  void pushOwesNothingWhereTheProjectOwesNoRun() {
    assertThat(new ReportRules(CHART).pushOwesVerification(TaskStatus.IN_PROGRESS, false))
        .isFalse();
  }

  @Example
  void pushWaitsWhileVerificationRuns() {
    assertThat(new ReportRules(CHART).pushOwesVerification(TaskStatus.VERIFYING, true)).isTrue();
  }

  @Example
  void pushGoesAfterPassedRunHandedBack() {
    assertThat(new ReportRules(CHART).pushOwesVerification(TaskStatus.REVIEW_PENDING, true))
        .isFalse();
  }

  @Example
  void roundAfterVerificationIsNotVerifiedAgain() {
    Optional<TaskStatus> landed =
        CHART.land(TaskStatus.CI_FAILED, new TaskMove.Reported(TaskStatus.CI_POLLING, true));

    assertThat(landed).contains(TaskStatus.CI_POLLING);
  }
}
