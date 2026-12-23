package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.RepeatFixes.Fix;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RepeatFixesTest {

  private static final String EARLIER = "1111111111111111111111111111111111111111";
  private static final String LATER = "2222222222222222222222222222222222222222";
  private static final Instant AFTER_RULE = Instant.parse("2026-12-30T10:00:00Z");

  @Test
  void repeatWhoseClassWasFixedWithinFourteenDaysAndPreventsNamesOnlyTestIsRefused() {
    Fix earlier =
        new Fix(EARLIER, Instant.parse("2026-12-20T10:00:00Z"), "A fix\n\nClass: stop writers\n");
    Fix later =
        new Fix(LATER, AFTER_RULE, "A fix\n\nClass: stop writers\nPrevents: a test for the case\n");

    assertThat(RepeatFixes.repeat(later, List.of(earlier, later)))
        .isEqualTo(
            "222222222 repeats a fix of its class and its Prevents names no fitness row, rule test"
                + " or type; name one, or say the class's register row is open with a proposal");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Prevents: a fitness row for stop writers",
        "Prevents: a rule test over every writer",
        "Prevents: the type StopReason, no free string",
        "Prevents: the register row of stop writers is open with a proposal"
      })
  void repeatNamingStructurePasses(String prevents) {
    Fix earlier =
        new Fix(EARLIER, Instant.parse("2026-12-20T10:00:00Z"), "A fix\n\nClass: stop writers\n");
    Fix later = new Fix(LATER, AFTER_RULE, "A fix\n\nClass: stop writers\n" + prevents + "\n");

    assertThat(RepeatFixes.repeat(later, List.of(earlier, later))).isEmpty();
  }

  @Test
  void classFixedFifteenDaysEarlierIsNoRepeat() {
    Fix earlier =
        new Fix(EARLIER, Instant.parse("2026-12-14T09:00:00Z"), "A fix\n\nClass: stop writers\n");
    Fix later = new Fix(LATER, AFTER_RULE, "A fix\n\nClass: stop writers\nPrevents: a test\n");

    assertThat(RepeatFixes.repeat(later, List.of(earlier, later))).isEmpty();
  }

  @Test
  void otherClassWithinFourteenDaysIsNoRepeat() {
    Fix earlier =
        new Fix(EARLIER, Instant.parse("2026-12-29T10:00:00Z"), "A fix\n\nClass: clock reads\n");
    Fix later = new Fix(LATER, AFTER_RULE, "A fix\n\nClass: stop writers\nPrevents: a test\n");

    assertThat(RepeatFixes.repeat(later, List.of(earlier, later))).isEmpty();
  }

  @Test
  void fixWhoseWrittenShaIsItselfFixIsRepeatWhateverItsClass() {
    Fix earlier =
        new Fix(EARLIER, Instant.parse("2026-01-02T10:00:00Z"), "A fix\n\nClass: clock reads\n");
    Fix later =
        new Fix(
            LATER,
            AFTER_RULE,
            "A fix\n\nClass: stop writers\nWritten: 1111111\nPrevents: a test\n");

    assertThat(RepeatFixes.repeat(later, List.of(earlier, later))).startsWith("222222222 repeats");
  }

  @Test
  void firstFixOfClassNeedsOnlyItsTest() {
    Fix first =
        new Fix(
            LATER,
            AFTER_RULE,
            "A fix\n\nClass: stop writers\nWritten: abc1234\nPrevents: a test\n");

    assertThat(RepeatFixes.repeat(first, List.of(first))).isEmpty();
  }

  @Test
  void repeatCommittedBeforeTheDecisionIsNotJudgedBecauseTheRuleIsNotRetroactive() {
    Fix earlier =
        new Fix(EARLIER, Instant.parse("2026-12-20T10:00:00Z"), "A fix\n\nClass: stop writers\n");
    Fix later =
        new Fix(
            LATER,
            Instant.parse("2026-12-22T10:00:00Z"),
            "A fix\n\nClass: stop writers\nPrevents: a test\n");

    assertThat(RepeatFixes.repeat(later, List.of(earlier, later))).isEmpty();
  }

  @Test
  void logOutputIsSplitIntoFixesWithTheirDates() {
    String log =
        "\u001e"
            + EARLIER
            + "\u001f2026-12-23T05:06:43+01:00\u001fA fix\n\nClass: x\n"
            + "\u001e"
            + LATER
            + "\u001f2026-12-24T05:06:43Z\u001fSecond\n";

    assertThat(RepeatFixes.parse(log))
        .extracting(Fix::date)
        .containsExactly(
            Instant.parse("2026-12-23T04:06:43Z"), Instant.parse("2026-12-24T05:06:43Z"));
  }
}
