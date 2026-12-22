package dev.jagt.orchestrator.task.observe;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ObservationTest {

  @Test
  void anUnreadObservationCoversNothing() {
    Observation unread = new Observation.Unread(Observation.Cause.CAPPED);

    assertThat(unread.isWhole()).isFalse();
  }

  @Test
  void anObservationIsWholeWhenItsCoverageIs() {
    Observation seenAll = () -> new Coverage(2, 2);

    assertThat(seenAll.isWhole()).isTrue();
  }

  @Test
  void anObservationIsNotWholeWhenItsCoverageIsNot() {
    Observation seenHalf = () -> new Coverage(1, 2);

    assertThat(seenHalf.isWhole()).isFalse();
  }
}
