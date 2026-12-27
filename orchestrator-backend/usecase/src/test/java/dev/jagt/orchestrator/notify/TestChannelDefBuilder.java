package dev.jagt.orchestrator.notify;

import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import java.util.List;
import lombok.With;
import org.jspecify.annotations.Nullable;

@With
public record TestChannelDefBuilder(
    @Nullable String kind,
    @Nullable String webhookEnv,
    @Nullable List<String> command,
    @Nullable String prompt,
    @Nullable List<String> tools,
    @Nullable String timeout,
    @Nullable String model,
    @Nullable String effort) {

  public static TestChannelDefBuilder channelDef() {
    return new TestChannelDefBuilder(null, null, null, null, null, null, null, null);
  }

  public ChannelDef build() {
    return new ChannelDef(kind, webhookEnv, command, prompt, tools, timeout, model, effort);
  }
}
