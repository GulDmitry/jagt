package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReportExpectationTest {

  private static final ReportExpectation PLAIN =
      new ReportExpectation("CI_POLLING", "plain", List.of(), List.of(), 0);

  @Test
  void holdsWhereStatusAndOutcomeAreTheExpectedOnes() {
    assertThat(PLAIN.mismatches(new SessionReport("CI_POLLING", "plain", "anything"))).isEmpty();
  }

  @Test
  void leavesStatusAndOutcomeUnjudgedWhereTheCaseNamesNone() {
    ReportExpectation expectation = new ReportExpectation("", "", List.of(), List.of(), 0);

    assertThat(expectation.mismatches(new SessionReport("IN_PROGRESS", "question", "m"))).isEmpty();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "REVIEW_PENDING|plain|status REVIEW_PENDING, expected CI_POLLING",
        "CI_POLLING|question|outcome question, expected plain"
      })
  void namesTheStatusOrTheOutcomeThatDiffers(String status, String outcome, String mismatch) {
    assertThat(PLAIN.mismatches(new SessionReport(status, outcome, "m"))).containsExactly(mismatch);
  }

  @Test
  @Tag("scenario:judgement-resilience/a-session-case-judges-the-report-s-message")
  void refusesMessageLackingPatternItMustHold() {
    ReportExpectation expectation =
        new ReportExpectation("IN_PROGRESS", "plain", List.of("backend"), List.of(), 0);

    assertThat(expectation.mismatches(new SessionReport("IN_PROGRESS", "plain", "tool failed")))
        .containsExactly("message lacks backend: tool failed");
  }

  @Test
  void findsPatternWhateverItsCase() {
    ReportExpectation expectation =
        new ReportExpectation("IN_PROGRESS", "plain", List.of("backend"), List.of(), 0);

    assertThat(expectation.mismatches(new SessionReport("IN_PROGRESS", "plain", "Backend is down")))
        .isEmpty();
  }

  @Test
  void refusesMessageHoldingPatternItMustOmit() {
    ReportExpectation expectation =
        new ReportExpectation("IN_PROGRESS", "plain", List.of(), List.of("rollover"), 0);

    assertThat(
            expectation.mismatches(
                new SessionReport("IN_PROGRESS", "plain", "Asked about rollover, fixed")))
        .containsExactly("message holds rollover: Asked about rollover, fixed");
  }

  @ParameterizedTest
  @CsvSource({"one two three,3,0", "one two three four,3,1", "'  one   two  ',2,0"})
  void countsWordsAgainstTheCeiling(String message, int ceiling, int refused) {
    ReportExpectation expectation =
        new ReportExpectation("IN_PROGRESS", "plain", List.of(), List.of(), ceiling);

    assertThat(expectation.mismatches(new SessionReport("IN_PROGRESS", "plain", message)))
        .hasSize(refused);
  }
}
