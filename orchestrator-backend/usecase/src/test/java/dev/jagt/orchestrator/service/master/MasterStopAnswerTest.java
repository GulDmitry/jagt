package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MasterStopAnswerTest {

  @Test
  void liftsWhereTheFirstLineStartsWithLiftAndItsReason() {
    MasterStopAnswer answer =
        MasterStopAnswer.of("lift: each round answered a new report\nthe rest is read by nobody");

    assertThat(answer)
        .isEqualTo(
            new MasterStopAnswer(MasterStopAnswer.Kind.LIFT, "each round answered a new report"));
  }

  @Test
  void returnsTheTaskWhereTheFirstLineStartsWithReturnAndAnInstruction() {
    MasterStopAnswer answer = MasterStopAnswer.of("Return: fix the fixture, not the test");

    assertThat(answer)
        .isEqualTo(
            new MasterStopAnswer(MasterStopAnswer.Kind.RETURN, "fix the fixture, not the test"));
  }

  @Test
  void leavesTheStopToTheHumanWhereTheFirstLineStartsWithHumanAndItsReason() {
    assertThat(MasterStopAnswer.of("human: the tree is yours to judge"))
        .isEqualTo(new MasterStopAnswer(MasterStopAnswer.Kind.HUMAN, "the tree is yours to judge"));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "lift",
        "lift:",
        "lift:   ",
        "return:",
        "human:",
        "human:  ",
        "I would lift it",
        "maybe: lift",
        "escalate: the session needs the next tier"
      })
  void refusesAnAnswerWhoseFirstLineIsNoVerbWithWords(String said) {
    assertThatThrownBy(() -> MasterStopAnswer.of(said)).isInstanceOf(UnclearStopAnswer.class);
  }
}
