package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.flow.role.CheckerRole;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.List;
import org.junit.jupiter.api.Test;

class TaskChartCompositionWaitsTest {

  @Test
  void theCheckersRunningJobsAreThoseWhoseRoleDeclaresThem() {
    Composition composition =
        new Composition(
            List.of(
                CheckerRegion.ACCEPTANCE,
                new CheckerRegion(new CheckerRole("lint", false, List.of("lint-read"), List.of())),
                new CheckerRegion(
                    new CheckerRole("audit", true, List.of("audit-read"), List.of()))));

    assertThat(composition.withJobs()).containsExactly("acceptance", "audit");
  }

  @Test
  void twoChartsOfDifferentCompositionsStandSideBySideInOneJvm() {
    TaskChart acceptanceOnly = new TaskChart(Composition.builtIn());
    TaskChart lintOnly =
        new TaskChart(
            Composition.of(
                List.of(new CheckerRole("lint", false, List.of("lint-read"), List.of()))));

    assertThat(acceptanceOnly.composition().checkers()).containsExactly("acceptance");
    assertThat(lintOnly.composition().checkers()).containsExactly("lint");
    assertThat(acceptanceOnly.chart().initial().toPlain()).doesNotContainKey("lint");
    assertThat(lintOnly.chart().initial().toPlain()).doesNotContainKey("acceptance");
  }

  @Test
  void chartKeepsTheCompositionItWasBuiltFrom() {
    Composition composition = new Composition(List.of());

    assertThat(new TaskChart(composition).composition()).isSameAs(composition);
  }

  @Test
  void taskWaitsOnTheHostWhilePollingChecksOrAwaitingItsDeploy() {
    assertThat(HandOverStatuses.waitsOnTheHost(TaskStatus.CI_POLLING)).isTrue();
    assertThat(HandOverStatuses.waitsOnTheHost(TaskStatus.IN_PROGRESS)).isFalse();
  }

  @Test
  void taskIsOutForReviewWhilePollingChecksOrReviewed() {
    assertThat(HandOverStatuses.outForReview(TaskStatus.REVIEWED)).isTrue();
    assertThat(HandOverStatuses.outForReview(TaskStatus.IN_PROGRESS)).isFalse();
  }

  @Test
  void reportStandsThroughReadOnlyWhenItWaitsOnAnAnswer() {
    assertThat(StatusSets.standsThroughRead(AgentReport.QUESTION)).isTrue();
    assertThat(StatusSets.standsThroughRead(AgentReport.WAIT)).isFalse();
  }
}
