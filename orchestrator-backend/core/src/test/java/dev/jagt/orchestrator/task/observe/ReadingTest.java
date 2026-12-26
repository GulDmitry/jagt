package dev.jagt.orchestrator.task.observe;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ReadingTest {

  @Test
  void wordsNameTheCauseOfAnUnreadableRead() {
    assertThat(new Reading.Unreadable<String>(Observation.Cause.UNREACHED).words())
        .isEqualTo("unreadable, unreached");
  }

  @Test
  void wordsNameTheSeamWhoseCredentialWasRefused() {
    assertThat(new Reading.Refused<String>("glab").words())
        .isEqualTo("glab refused the credential");
  }

  @Test
  void wordsSayReadAndGoneApart() {
    assertThat(new Reading.Read<>("x").words()).isEqualTo("read");
    assertThat(new Reading.Gone<String>().words()).isEqualTo("gone");
  }
}
