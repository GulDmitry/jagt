package dev.jagt.orchestrator.task.acceptance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class AcceptanceVerdictOverBudgetTest {

  @Tag("scenario:acceptance/a-check-over-its-spend-ceiling-stops-as-a-budget")
  @Test
  void overBudgetWhenTheCallReachedItsSpendCeiling() {
    AcceptanceVerdict verdict =
        AcceptanceVerdict.failed("abc", "spend ceiling reached: Reached maximum budget ($2.55)");

    assertThat(verdict.ending()).isEqualTo(AcceptanceEnding.OVER_BUDGET);
  }
}
