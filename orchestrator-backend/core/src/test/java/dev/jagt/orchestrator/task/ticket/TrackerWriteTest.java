package dev.jagt.orchestrator.task.ticket;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TrackerWriteTest {

  @ParameterizedTest
  @CsvSource(
      value = {"'',''", "'  ','  '"},
      quoteCharacter = '\'')
  void writesNothingWhenBothPartsAreBlank(String transition, String comment) {

    assertThat(new TrackerWrite(transition, comment).isEmpty()).isTrue();
  }

  @ParameterizedTest
  @CsvSource(
      value = {"Done,''", "'',note", "Done,note"},
      quoteCharacter = '\'')
  void writesSomethingWhenEitherPartHoldsText(String transition, String comment) {

    assertThat(new TrackerWrite(transition, comment).isEmpty()).isFalse();
  }

  @Test
  void stripsTheTransitionAndTheComment() {
    TrackerWrite write = new TrackerWrite("  Done ", " note\n");

    assertThat(write.transition()).isEqualTo("Done");
    assertThat(write.comment()).isEqualTo("note");
  }

  @Test
  void fillsTheTicketTheLinkAndTheReasonIntoTheComment() {
    TrackerWrite write = new TrackerWrite("In Review", "{ticket}: {link} ({reason})");

    TrackerWrite rendered = write.rendered("ABC-42", "https://host/r/7", "checks keep failing");

    assertThat(rendered.comment()).isEqualTo("ABC-42: https://host/r/7 (checks keep failing)");
    assertThat(rendered.transition()).isEqualTo("In Review");
  }

  @Test
  void leavesTheTransitionAsWrittenWhereItHoldsBraces() {
    TrackerWrite write = new TrackerWrite("{ticket}", "");

    assertThat(write.rendered("ABC-42", "", "").transition()).isEqualTo("{ticket}");
  }
}
