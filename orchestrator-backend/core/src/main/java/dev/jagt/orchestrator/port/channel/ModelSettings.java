package dev.jagt.orchestrator.port.channel;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * What a model channel runs: the prompt file, the MCP servers the run may use in full, how long it
 * may take and, when set, its own model and effort.
 */
public record ModelSettings(
    Path prompt,
    List<String> servers,
    Duration timeout,
    @Nullable String model,
    @Nullable String effort) {

  public ModelSettings {
    servers = List.copyOf(servers);
  }
}
