package dev.jagt.orchestrator.job;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.observe.Writing;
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
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void aFaultThatSaysNoneIsFaultedWithAnUnnamedCause() {
    assertThat(JobOutcome.faulted("none")).isEqualTo(JobOutcome.faulted("no cause was reported"));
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

  @Test
  void aWriteThatLandedIsRan() {
    assertThat(JobOutcome.of(new Writing.Written())).isEqualTo(JobOutcome.ran());
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void aWriteThatFailedIsFaultedWithItsCause() {
    Writing write = new Writing.Unwritten("disk full");

    assertThat(JobOutcome.of(write)).isEqualTo(JobOutcome.faulted("disk full"));
  }

  @Test
  @Tag("scenario:unattended-work/a-job-handles-a-failure-itself")
  void aWriteThatAnsweredNothingIsFaulted() {
    assertThat(JobOutcome.of((Writing) null))
        .isEqualTo(JobOutcome.faulted("the write returned no outcome"));
  }

  @Test
  @Tag("scenario:unattended-work/a-task-moved-on-while-a-job-read-it")
  void aWriteWhoseWorktreeWasRemovedIsGoneNamingWhatVanished() {
    Writing write = new Writing.Gone("worktree /removed");

    assertThat(JobOutcome.of(write)).isEqualTo(JobOutcome.gone("worktree /removed"));
  }
}
