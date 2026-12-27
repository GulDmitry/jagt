package dev.jagt.orchestrator.adapter.channel;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import org.junit.jupiter.api.Test;

abstract class CommandChannelContractTest {

  private static final ChannelMessage DEPLOYED =
      new ChannelMessage("deployed", "ABC-42", null, "deployed", "landed", Attempt.untracked());

  abstract ChannelDriver driver();

  abstract ChannelAddress landing();

  abstract ChannelAddress refusing();

  @Test
  void namesItsKindForTheChannelsOfJagtYml() {
    assertThat(driver().kind()).isNotBlank();
  }

  @Test
  void answersDeliveredWhereTheAddressLands() {
    assertThat(driver().deliver(landing(), DEPLOYED)).isEqualTo(new Delivery.Delivered());
  }

  @Test
  void answersFailedWhereTheAddressRefusesThePost() {
    assertThat(driver().deliver(refusing(), DEPLOYED)).isInstanceOf(Delivery.Failed.class);
  }
}
