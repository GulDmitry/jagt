package dev.jagt.orchestrator.stand.realwork;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RealWorkCorpusFlowsTest {

  @Test
  void everyShippedCaseNamesItsDryEndLine() {
    List<String> without =
        RealWorkCorpus.shipped().cases().stream()
            .filter(one -> one.expects().dry().isEmpty())
            .map(RealWorkCase::id)
            .toList();

    assertThat(without).isEmpty();
  }

  @Test
  void everyHappyPathFlowHasItsOwnCase() {
    List<String> flows =
        RealWorkCorpus.shipped().cases().stream()
            .filter(one -> "Happy-path flows".equals(one.family()))
            .map(one -> one.expects().must().substring(0, one.expects().must().indexOf(':')))
            .toList();

    assertThat(flows)
        .containsExactly(
            "start",
            "plan",
            "hand-back",
            "review round",
            "ship",
            "deploy",
            "done",
            "artifacts",
            "ship after a deploy",
            "past a deploy");
  }

  @Test
  void everyFirstDayRegressionIsMarkedRedForItsTask() {
    List<String> marks =
        RealWorkCorpus.shipped().cases().stream()
            .filter(one -> "The first real-work day".equals(one.family()))
            .map(one -> one.id() + " " + one.expects().red())
            .toList();

    assertThat(marks)
        .containsExactly(
            "R1 JAGT-945",
            "R2 JAGT-938",
            "R3 JAGT-926",
            "R4 JAGT-931",
            "R5 JAGT-923",
            "R6 JAGT-924",
            "R7 JAGT-938");
  }
}
