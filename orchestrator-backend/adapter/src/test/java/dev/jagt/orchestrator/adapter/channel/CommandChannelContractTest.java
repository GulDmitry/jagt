package dev.jagt.orchestrator.adapter.channel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import org.junit.jupiter.api.Test;

abstract class CommandChannelContractTest {

  private static final ChannelMessage DEPLOYED =
      new ChannelMessage("deployed", "ABC-42", null, "deployed", "landed");

  abstract ChannelDriver driver();

  abstract ChannelAddress landing();

  abstract ChannelAddress refusing();

  @Test
  void namesItsKindForTheChannelsOfJagtYml() {
    assertThat(driver().kind()).isNotBlank();
  }

  @Test
  void takesThePostWhereTheAddressLands() {
    assertThatCode(() -> driver().deliver(landing(), DEPLOYED)).doesNotThrowAnyException();
  }

  @Test
  void throwsPortFailureWhereTheAddressRefusesThePost() {
    assertThatThrownBy(() -> driver().deliver(refusing(), DEPLOYED))
        .isInstanceOf(PortFailure.class);
  }
}
