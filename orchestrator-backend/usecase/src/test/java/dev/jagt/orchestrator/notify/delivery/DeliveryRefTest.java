package dev.jagt.orchestrator.notify.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.turn.ToldOnce.Due;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class DeliveryRefTest {

  private final DeliveryRef ref = new DeliveryRef("ABC-1", "deployed", "chat", "k1", 5L);

  @Test
  void isOwedByTheDueOfItsPointItsChannelAndItsKey() {
    assertThat(ref.isOwed(new Due("deployed", "chat", "k1", 9L))).isTrue();
  }

  @ParameterizedTest
  @CsvSource({"merged,chat,k1", "deployed,desk,k1", "deployed,chat,k2"})
  void isNotOwedByTheDueOfAnotherPointChannelOrKey(String point, String channel, String key) {
    assertThat(ref.isOwed(new Due(point, channel, key, 5L))).isFalse();
  }
}
