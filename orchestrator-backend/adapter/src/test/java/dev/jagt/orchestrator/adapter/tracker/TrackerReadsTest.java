package dev.jagt.orchestrator.adapter.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.ticket.TicketCopy;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TrackerReadsTest {

  private static final TokenUsage SPENT = TokenUsage.ofCall(9_000, 0, 80, 0.02);

  @Test
  void readsTheFactsAndCarriesWhatTheCallCost() {
    Billed<String> billed = TrackerReads.billed(new Answer<>(Optional.of("ABC-42"), SPENT));

    assertThat(billed.reading()).isEqualTo(new Reading.Read<>("ABC-42"));
    assertThat(billed.usage()).isEqualTo(SPENT);
  }

  @Test
  void refusesTheCredentialWhereTheTrackerAnswered401() {
    Billed<String> billed = TrackerReads.billed(Answer.failed(SPENT, "HTTP 401 Unauthorized"));

    assertThat(billed.reading()).isEqualTo(new Reading.Refused<>("tracker"));
    assertThat(billed.failure()).isEqualTo("HTTP 401 Unauthorized");
    assertThat(billed.usage()).isEqualTo(SPENT);
  }

  @Test
  void isUnreadableWhereTheReadFailedForAnotherCause() {
    Billed<String> billed = TrackerReads.billed(Answer.failed(SPENT, "timed out"));

    assertThat(billed.reading()).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(billed.failure()).isEqualTo("timed out");
  }

  @Test
  void isUnreadableWhereNobodyGotToAsk() {
    Billed<String> billed = TrackerReads.billed(Answer.unavailable());

    assertThat(billed.reading()).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
  }

  @Test
  void countsTheCallsTheReadGateRefused() {
    Answer<String> refused = new Answer<>(Optional.empty(), SPENT, "gate", 1, Optional.empty());

    assertThat(TrackerReads.billed(refused).refusals()).isEqualTo(1);
  }

  @Test
  void isGoneWhereTheItemHoldsNoText() {
    Billed<TicketCopy> billed =
        TrackerReads.copied(new Answer<>(Optional.of(new TicketCopy("", "")), SPENT));

    assertThat(billed.reading()).isEqualTo(new Reading.Gone<>());
    assertThat(billed.usage()).isEqualTo(SPENT);
  }

  @Test
  void readsTheCopyWhereTheItemHoldsText() {
    Billed<TicketCopy> billed =
        TrackerReads.copied(new Answer<>(Optional.of(new TicketCopy("Greet", "")), SPENT));

    assertThat(billed.facts().map(TicketCopy::text)).contains("Greet");
  }
}
