package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class JobOutcomeTest {

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void aReadThatAnsweredNothingAndSaidWhyIsFaultedWithThatCause() {
    Answer<String> read = Answer.failed(TokenUsage.NONE, "host unreachable");

    assertThat(JobOutcome.of(read)).isEqualTo(JobOutcome.faulted("host unreachable"));
  }

  @Test
  void aReadThatAnsweredIsRanWhateverItSaidBesides() {
    Answer<String> read =
        new Answer<>(Optional.of("verdict"), TokenUsage.NONE, "a retry was needed");

    assertThat(JobOutcome.of(read)).isEqualTo(JobOutcome.ran());
  }

  @Test
  void aReadThatNeverHappenedIsRanForItSaidNoCause() {
    Answer<String> read = Answer.unavailable();

    assertThat(JobOutcome.of(read)).isEqualTo(JobOutcome.ran());
  }
}
