package dev.jagt.orchestrator.adapter.codehost.cli;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class HostAnswersTest {

  @Test
  void readsTheFactsTheHostGave() {
    Answer<List<String>> answer = new Answer<>(Optional.of(List.of("11")), TokenUsage.NONE);

    assertThat(HostAnswers.reading(answer)).isEqualTo(new Reading.Read<>(List.of("11")));
  }

  @Test
  @Tag("scenario:principles/a-code-host-read-the-host-refused")
  void refusesNamingTheSeamWhenTheHostRejectedTheCredential() {
    Answer<List<String>> answer =
        Answer.unreached(new ReachLost("gh", "git.example.invalid", List.of(), "HTTP 401"));

    assertThat(HostAnswers.reading(answer)).isEqualTo(new Reading.Refused<>("gh"));
  }

  @Test
  void isUnreadableWhenTheHostCouldNotBeReached() {
    Answer<List<String>> answer =
        Answer.unreached(
            new ReachLost("gh", "git.example.invalid", List.of(), "gh cannot reach the host"));

    assertThat(HostAnswers.reading(answer))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.UNREACHED));
  }

  @Test
  void isUnreadableWhenTheReadFailedWithItsOwnSentence() {
    Answer<List<String>> answer = Answer.failed(TokenUsage.NONE, "gh exited 1");

    assertThat(HostAnswers.reading(answer))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
  }

  @Test
  void billedReadsTheFactsAndCarriesWhatTheCallCost() {
    TokenUsage spent = TokenUsage.ofCall(10, 0, 1, 0.5);

    Billed<String> billed = HostAnswers.billed("codehost", new Answer<>(Optional.of("x"), spent));

    assertThat(billed.reading()).isEqualTo(new Reading.Read<>("x"));
    assertThat(billed.usage()).isEqualTo(spent);
  }

  @Test
  void billedRefusesNamingTheSeamWhereTheHostAnswered401() {
    Billed<String> billed =
        HostAnswers.billed("codehost", Answer.failed(TokenUsage.NONE, "HTTP 401 Unauthorized"));

    assertThat(billed.reading()).isEqualTo(new Reading.Refused<>("codehost"));
    assertThat(billed.failure()).isEqualTo("HTTP 401 Unauthorized");
  }

  @Test
  void billedIsUnreadableWhereTheReadFailedForAnotherCause() {
    Billed<String> billed =
        HostAnswers.billed("codehost", Answer.failed(TokenUsage.NONE, "timed out"));

    assertThat(billed.reading()).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(billed.failure()).isEqualTo("timed out");
  }

  @Test
  void notedKeepsTheHostsWordsAndCostsNothing() {
    Billed<String> billed = HostAnswers.noted(Answer.failed(TokenUsage.NONE, "no request at u"));

    assertThat(billed.reading()).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(billed.failure()).isEqualTo("no request at u");
    assertThat(billed.usage()).isEqualTo(TokenUsage.NONE);
  }

  @Test
  void notedIsGoneWhereTheHostGaveNothingAndNoFailure() {
    assertThat(HostAnswers.noted(Answer.<String>unavailable()).reading())
        .isEqualTo(new Reading.Gone<>());
  }

  @Test
  void isGoneWhenTheHostGaveNothingAndNoFailure() {
    assertThat(HostAnswers.reading(Answer.<List<String>>unavailable()))
        .isEqualTo(new Reading.Gone<>());
  }
}
