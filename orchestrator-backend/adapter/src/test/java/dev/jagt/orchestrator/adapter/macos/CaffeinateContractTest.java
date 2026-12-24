package dev.jagt.orchestrator.adapter.macos;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.host.KeepAwake;
import org.junit.jupiter.api.Test;

abstract class CaffeinateContractTest {

  abstract KeepAwake keepAwake();

  abstract boolean awake();

  @Test
  void holdingKeepsTheMachineAwake() {
    keepAwake().hold();

    assertThat(awake()).isTrue();
  }

  @Test
  void releasingEndsWhatWasHeld() {
    keepAwake().hold();

    keepAwake().release();

    assertThat(awake()).isFalse();
  }

  @Test
  void holdingTwiceNeedsOneRelease() {
    keepAwake().hold();
    keepAwake().hold();

    keepAwake().release();

    assertThat(awake()).isFalse();
  }

  @Test
  void releasingWhatIsNotHeldChangesNothing() {
    keepAwake().release();

    assertThat(awake()).isFalse();
  }
}
