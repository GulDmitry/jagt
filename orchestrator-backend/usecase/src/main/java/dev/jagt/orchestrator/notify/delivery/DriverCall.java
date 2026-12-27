package dev.jagt.orchestrator.notify.delivery;

import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.service.Causes;
import lombok.extern.slf4j.Slf4j;

/** The one place a driver that throws becomes a failed answer carrying its cause. */
@Slf4j
final class DriverCall {

  private DriverCall() {}

  static Delivery answer(
      ChannelDriver driver, ChannelAddress address, ChannelMessage message, boolean retry) {
    try {
      return driver.deliver(address, message);
    } catch (PortFailure failure) {
      String cause = Causes.of(failure);
      log.atDebug()
          .setMessage("notification driver failed")
          .addKeyValue("channel", address.name())
          .addKeyValue("cause", cause)
          .log();
      return new Delivery.Failed(retry, cause);
    }
  }
}
