package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.RoundReviewer.Judgement;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Verdict;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class RoundAnswersTest {

  private final JsonMapper mapper = new JsonMapper();

  @Test
  @Tag("scenario:protocol/a-word-outside-the-vocabulary")
  void readerThatWroteNoneAsItsFailureHasNoFailure() throws Exception {
    var envelope =
        mapper.readTree(
            "{\"structured_output\":{\"failure\":\"none\",\"verdict\":\"ready\",\"findings\":[]}}");

    Judgement judged =
        RoundAnswers.judged(new HeadlessReply(envelope, TokenUsage.NONE, "")).facts().orElseThrow();

    assertThat(judged.failure()).isEmpty();
    assertThat(judged.verdict()).isEqualTo(Verdict.READY);
  }

  @Test
  @Tag("scenario:protocol/a-word-outside-the-vocabulary")
  void readerThatNamedItsFailureKeepsIt() throws Exception {
    var envelope =
        mapper.readTree(
            "{\"structured_output\":{\"failure\":\"git show was refused\","
                + "\"verdict\":\"not ready\",\"findings\":[]}}");

    Judgement judged =
        RoundAnswers.judged(new HeadlessReply(envelope, TokenUsage.NONE, "")).facts().orElseThrow();

    assertThat(judged.failure()).isEqualTo("git show was refused");
  }
}
