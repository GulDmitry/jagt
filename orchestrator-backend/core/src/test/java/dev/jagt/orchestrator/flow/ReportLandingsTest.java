package dev.jagt.orchestrator.flow;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReportLandingsTest {

  @ParameterizedTest
  @CsvSource({"CI_POLLING,true,true", "CI_POLLING,false,false", "REVIEW_PENDING,true,false"})
  void missesTheShipOnlyWhenCiPollingLinksNothingButForeignRequests(
      TaskStatus said, boolean everyLinkForeign, boolean missed) {
    assertThat(ReportLandings.missedShip(said, everyLinkForeign)).isEqualTo(missed);
  }

  @Test
  void leavesTheTaskWhereItStandsWhenTheShipIsMissed() {
    assertThat(ReportLandings.landing(TaskStatus.CI_POLLING, TaskStatus.IN_PROGRESS, true))
        .isEqualTo(TaskStatus.IN_PROGRESS);
  }

  @Test
  void landsOnTheReportedStatusWhenAnyLinkIsOwned() {
    assertThat(ReportLandings.landing(TaskStatus.CI_POLLING, TaskStatus.IN_PROGRESS, false))
        .isEqualTo(TaskStatus.CI_POLLING);
  }
}
