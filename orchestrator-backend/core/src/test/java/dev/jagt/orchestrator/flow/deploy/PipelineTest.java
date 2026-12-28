package dev.jagt.orchestrator.flow.deploy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class PipelineTest {

  @ParameterizedTest
  @CsvSource({"success,GREEN", "failed,RED", "running,RUNNING", "none,NONE", "unknown,UNKNOWN"})
  void readsJagtsFiveWordsAsVerdict(String said, Pipeline verdict) {
    assertThat(Pipeline.of(said)).isEqualTo(verdict);
  }

  @ParameterizedTest
  @CsvSource({"GREEN,success", "RED,failed", "RUNNING,running", "NONE,none", "UNKNOWN,unknown"})
  void saysEachVerdictInTheWordItIsReadBackFrom(Pipeline verdict, String said) {
    assertThat(verdict.said()).isEqualTo(said);
    assertThat(Pipeline.of(verdict.said())).isEqualTo(verdict);
  }

  @Test
  void refusesToReadFinishedRunAsPassedOne() {
    assertThat(Pipeline.of("COMPLETED")).isEqualTo(Pipeline.UNKNOWN);
  }

  @Test
  void ranksRedRunAsWorseNewsThanNoAnswerYetAndThatWorseThanGreen() {
    assertThat(Pipeline.RED.severity()).isLessThan(Pipeline.RUNNING.severity());
    assertThat(Pipeline.RUNNING.severity()).isLessThan(Pipeline.UNKNOWN.severity());
    assertThat(Pipeline.UNKNOWN.severity()).isLessThan(Pipeline.NONE.severity());
    assertThat(Pipeline.NONE.severity()).isLessThan(Pipeline.GREEN.severity());
  }

  @ParameterizedTest
  @CsvSource({"Success,GREEN", "FaIlEd,RED", "Running,RUNNING"})
  void reachesTheSameVerdictHoweverItIsCapitalised(String hostStatus, Pipeline verdict) {
    assertThat(Pipeline.of(hostStatus)).isEqualTo(verdict);
  }

  @ParameterizedTest
  @CsvSource(
      nullValues = "UNREAD",
      value = {"UNREAD", "''", "'   '"})
  void reportsTheChecksUnreadWhenNothingHasBeenReadYet(String hostStatus) {
    assertThat(Pipeline.of(hostStatus)).isEqualTo(Pipeline.UNKNOWN);
  }

  @ParameterizedTest
  @CsvSource({"wobbly", "sideways", "canceled", "in_progress"})
  void reportsTheChecksUnreadRatherThanGuessingAtWordOutsideTheFive(String hostStatus) {
    assertThat(Pipeline.of(hostStatus)).isEqualTo(Pipeline.UNKNOWN);
  }
}
