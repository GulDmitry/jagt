package dev.jagt.orchestrator.notify.delivery;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.testing.FakeLogCapture;
import dev.jagt.orchestrator.testing.FakeReach;
import org.junit.jupiter.api.Test;

class DeliveryReportsTest {

  private final FakeReach reach = new FakeReach();
  private final DeliveryReports reports = new DeliveryReports(reach);
  private final DeliveryRef ref = new DeliveryRef("ABC-1", "deployed", "chat", "k1", 5L);

  @Test
  void warnsOnceAndMarksChannelWhenFirstTryOfRetryingDeliveryFails() {
    try (FakeLogCapture log = new FakeLogCapture(DeliveryReports.class)) {
      reports.retrying(ref, 1, "busy");

      assertThat(log.events())
          .filteredOn(event -> "notification not delivered".equals(event.getMessage()))
          .singleElement()
          .satisfies(event ->
              assertThat(event.getKeyValuePairs())
                  .extracting(pair -> pair.key + "=" + pair.value)
                  .containsExactly(
                      "channel=chat",
                      "point=deployed",
                      "task=ABC-1",
                      "cause=busy",
                      "effect=tried again until it lands"));
    }
    assertThat(reach.standing())
        .singleElement()
        .satisfies(lost -> {
          assertThat(lost.host()).isEqualTo("chat");
          assertThat(lost.said()).isEqualTo("chat cannot tell deployed: busy");
        });
  }

  @Test
  void warnsNoMoreButKeepsMarkWhenLaterTryFails() {
    try (FakeLogCapture log = new FakeLogCapture(DeliveryReports.class)) {
      reports.retrying(ref, 2, "busy");

      assertThat(log.events()).isEmpty();
    }
    assertThat(reach.standing()).hasSize(1);
  }
}
