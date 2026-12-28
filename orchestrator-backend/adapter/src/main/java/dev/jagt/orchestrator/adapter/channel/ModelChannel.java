package dev.jagt.orchestrator.adapter.channel;

import com.fasterxml.jackson.annotation.JsonInclude;
import dev.jagt.orchestrator.notify.channel.ModelChannels;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.RoutingAssistant.ChannelReport;
import dev.jagt.orchestrator.port.channel.Attempt;
import dev.jagt.orchestrator.port.channel.ChannelAddress;
import dev.jagt.orchestrator.port.channel.ChannelDriver;
import dev.jagt.orchestrator.port.channel.ChannelMessage;
import dev.jagt.orchestrator.port.channel.ModelSettings;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.text.Blank;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * A channel that is one model call: the owner's prompt gets one JSON object and answers one JSON
 * object, so the chat, its text and its login are the prompt's and the MCP servers' business.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ModelChannel implements ChannelDriver {

  private static final JsonMapper MAPPER = JsonMapper.builder().build();

  private final ModelChannels channels;
  private final Assistants assistants;

  @Override
  public String kind() {
    return "model";
  }

  @Override
  public List<Fault> faults(ChannelAddress address) {
    return channels.faults(address.name());
  }

  @Override
  public Delivery deliver(ChannelAddress address, ChannelMessage message) {
    ModelSettings settings = channels.of(address.name()).settings();
    if (settings == null) {
      return new Delivery.Failed(false, "channel settings are wrong: see the startup report");
    }
    String prompt;
    try {
      prompt = Files.readString(settings.prompt());
    } catch (IOException unreadable) {
      log.atWarn()
          .setMessage("model channel prompt unreadable")
          .addKeyValue("channel", address.name())
          .addKeyValue("file", settings.prompt())
          .setCause(unreadable)
          .log();
      return new Delivery.Failed(false, "prompt file cannot be read");
    }
    Answer<ChannelReport> answer =
        assistants
            .routing()
            .deliver(address.name(), prompt, inputOf(message, message.attempt()), settings);
    return deliveryOf(address, message, answer);
  }

  private static Delivery deliveryOf(
      ChannelAddress address, ChannelMessage message, Answer<ChannelReport> answer) {
    ChannelReport report = answer.facts().orElse(null);
    if (report == null) {
      String why = answer.failure().isBlank() ? "no answer fits the schema" : answer.failure();
      return new Delivery.Failed(false, "answer invalid: " + why);
    }
    log.atDebug()
        .setMessage("model channel answered")
        .addKeyValue("channel", address.name())
        .addKeyValue("ref", message.point())
        .addKeyValue("outcome", report.outcome())
        .addKeyValue("reason", report.reason())
        .addKeyValue("said", report.evidence())
        .log();
    return switch (report.outcome()) {
      case DELIVERED ->
          report.evidence().isBlank()
              ? new Delivery.Failed(false, "answer invalid: delivered with no evidence")
              : new Delivery.Delivered();
      case SKIPPED -> new Delivery.Skipped(reasonOf(report));
      case FAILED -> new Delivery.Failed(report.retry(), reasonOf(report));
    };
  }

  private static String reasonOf(ChannelReport report) {
    return report.reason().isBlank() ? "no reason given" : report.reason();
  }

  private static String inputOf(ChannelMessage message, Attempt attempt) {
    return MAPPER.writeValueAsString(
        new Input(
            message.point(),
            attempt.deliveryKey(),
            attempt.number(),
            attempt.test(),
            attempt.placeholders(),
            Blank.toNull(message.title()),
            Blank.toNull(message.text())));
  }

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record Input(
      String point,
      String deliveryKey,
      int attempt,
      boolean test,
      Map<String, String> placeholders,
      @Nullable String title,
      @Nullable String text) {}
}
