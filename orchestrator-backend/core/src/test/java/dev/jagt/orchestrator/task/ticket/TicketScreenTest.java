package dev.jagt.orchestrator.task.ticket;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.task.ticket.TicketScreen.Kind;
import dev.jagt.orchestrator.task.ticket.TicketScreen.Refusal;
import java.util.List;
import java.util.regex.PatternSyntaxException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TicketScreenTest {

  @ParameterizedTest
  @CsvSource({
    "'ABC-\\d+ salary', 'Please see ABC-42 SALARY table'",
    "'iban', 'wire to my IBAN today'",
    "'^secret', 'secret first line'"
  })
  void refusesTicketWhoseTextMatchesPatternCaseAside(String pattern, String text) {
    TicketScreen screen = new TicketScreen(List.of(pattern), List.of());

    assertThat(screen.refusal(text, List.of())).contains(new Refusal(Kind.REFUSE_PATTERN, pattern));
  }

  @Test
  void passesTicketWhoseTextMatchesNoPattern() {
    TicketScreen screen = new TicketScreen(List.of("iban", "salary"), List.of());

    assertThat(screen.refusal("The widget layout is off", List.of())).isEmpty();
  }

  @Test
  void refusesTheFirstPatternThatMatchesWhenSeveralDo() {
    TicketScreen screen = new TicketScreen(List.of("widget", "layout"), List.of());

    assertThat(screen.refusal("The widget layout is off", List.of()))
        .contains(new Refusal(Kind.REFUSE_PATTERN, "widget"));
  }

  @Test
  void refusesOnTheTextBeforeLookingAtTheAttachments() {
    TicketScreen screen = new TicketScreen(List.of("widget"), List.of("png"));

    assertThat(screen.refusal("The widget layout is off", List.of("exe")))
        .contains(new Refusal(Kind.REFUSE_PATTERN, "widget"));
  }

  @Test
  void throwsNamingThePatternWhenItDoesNotCompile() {
    TicketScreen screen = new TicketScreen(List.of("(unclosed"), List.of());

    assertThatThrownBy(() -> screen.refusal("The widget layout is off", List.of()))
        .isInstanceOf(PatternSyntaxException.class)
        .extracting(failure -> ((PatternSyntaxException) failure).getPattern())
        .isEqualTo("(unclosed");
  }

  @Test
  void screensNothingWhenNoPatternAndNoAllowListAreSet() {
    TicketScreen screen = new TicketScreen(List.of(" ", ""), List.of(" "));

    assertThat(screen.isEmpty()).isTrue();
    assertThat(screen.refusal("iban salary", List.of("exe"))).isEmpty();
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "REFUSE_PATTERN|iban|the ticket's text matches the refuse pattern iban|refuse-pattern",
        "PATTERN_UNUSABLE|(unclosed|the refuse pattern (unclosed does not compile|pattern-unusable",
        "ATTACHMENT_TYPE|xlsx|the ticket carries a xlsx attachment, which tracker.screen does not"
            + " allow|attachment-type"
      })
  void namesTheKindAndThePatternOrTypeInTheReasonNeverTheMatchedText(
      Kind kind, String detail, String reason, String id) {
    Refusal refusal = new Refusal(kind, detail);

    assertThat(refusal.reason()).isEqualTo(reason);
    assertThat(kind.id()).isEqualTo(id);
  }
}
