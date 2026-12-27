package dev.jagt.orchestrator.command.builtin;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.notify.delivery.SendProbe;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Delivery;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class NotifyCommand implements GlobalCommand {

  private final SendProbe probe;

  @Override
  public String id() {
    return "notify";
  }

  @Override
  public int rank() {
    return 188;
  }

  @Override
  public List<String> usage() {
    return List.of("notify <channel>");
  }

  @Override
  public String hint() {
    return "send one test message to a notification channel";
  }

  @Override
  public Optional<String> whyNotTheArbiter() {
    return Optional.of("a test message posts in the human's name");
  }

  @Override
  public boolean available() {
    return !probe.channelNames().isEmpty();
  }

  @Override
  public String run(String tail) {
    String channel = tail.strip();
    if (channel.isEmpty()) {
      throw new IllegalArgumentException("name a channel: " + probe.channelNames());
    }
    return switch (probe.send(channel)) {
      case Delivery.Delivered _ -> channel + " delivered the test message";
      case Delivery.Skipped skipped -> channel + " skipped the test message: " + skipped.reason();
      case Delivery.Failed failed ->
          channel + " did not deliver the test message: " + failed.reason();
      case null -> throw new IllegalStateException("channel " + channel + " answered nothing");
    };
  }
}
