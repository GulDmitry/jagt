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
  void wordsCarryTheSentenceTheUnreadableSourceGave() {
    assertThat(new Reading.Unreadable<String>(Observation.Cause.FAILED, "server timed out").words())
        .isEqualTo("unreadable, failed: server timed out");
  }

  @Test
  void nextReadKeepsTheSentenceOfAnUnreadableRead() {
    assertThat(
            new Reading.Unreadable<String>(Observation.Cause.FAILED, "server timed out")
                .then(_ -> new Reading.Read<>(1)))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED, "server timed out"));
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

  @Test
  void nextReadRunsOnTheFactTheReadHolds() {
    Reading<Integer> next =
        new Reading.Read<>("abc").then(text -> new Reading.Read<>(text.length()));

    assertThat(next).isEqualTo(new Reading.Read<>(3));
  }

  @Test
  void nextReadIsNotAskedWhereTheFirstWasUnreadableRefusedOrGone() {
    assertThat(
            new Reading.Unreadable<String>(Observation.Cause.FAILED)
                .then(_ -> new Reading.Read<>(1)))
        .isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
    assertThat(new Reading.Refused<String>("glab").then(_ -> new Reading.Read<>(1)))
        .isEqualTo(new Reading.Refused<>("glab"));
    assertThat(new Reading.Gone<String>().then(_ -> new Reading.Read<>(1)))
        .isEqualTo(new Reading.Gone<>());
  }
}
