package dev.jagt.orchestrator.stand.realwork.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.stand.StandFailure;
import org.junit.jupiter.api.Test;

class RunTrackTest {

  @Test
  void aTrackIsFoundByItsLowercaseName() {
    assertThat(RunTrack.named("desktop")).isEqualTo(RunTrack.DESKTOP);
  }

  @Test
  void anUnknownTrackIsRefusedNamingIt() {
    assertThatThrownBy(() -> RunTrack.named("cloud"))
        .isInstanceOf(StandFailure.class)
        .hasMessageContaining("cloud");
  }
}
