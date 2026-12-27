package dev.jagt.orchestrator.notify.channel;

import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.channel.ChannelDriver.Fault;
import dev.jagt.orchestrator.port.channel.ModelSettings;
import dev.jagt.orchestrator.service.ConfigFile.NotificationsConfig.ChannelDef;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.observe.Reading;
import dev.jagt.orchestrator.task.text.Blank;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.stereotype.Component;

/** What {@code jagt.yml} says a model channel runs, or what is wrong with how it says it. */
@Component
@RequiredArgsConstructor
@Slf4j
public class ModelChannels {

  private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(5);

  private final ConfigService config;
  private final OrchestratorPaths paths;
  private final McpHealth mcp;

  /**
   * Everything wrong with the channel as written, a server the agent CLI does not list included;
   * when the CLI's list cannot be read, no server is called unknown.
   */
  public List<Fault> faults(String channel) {
    Resolved resolved = of(channel);
    ModelSettings settings = resolved.settings();
    if (settings == null || !(mcp.servers() instanceof Reading.Read<List<String>>(var listed))) {
      return resolved.faults();
    }
    List<String> unknown =
        settings.servers().stream().filter(name -> !listed.contains(name)).toList();
    return unknown.isEmpty()
        ? List.of()
        : List.of(
            new Fault(
                "tools",
                "names " + unknown + ", which the agent CLI does not list; it lists " + listed));
  }

  public Resolved of(String channel) {
    ChannelDef def = config.load().notifications().channelDefs().get(channel);
    if (def == null) {
      return new Resolved(null, List.of(new Fault("kind", "names no channel")));
    }
    List<Fault> faults = new ArrayList<>();
    Path prompt = promptOf(def, faults);
    List<String> servers = serversOf(def, faults);
    Duration timeout = timeoutOf(def, faults);
    if (!faults.isEmpty()) {
      return new Resolved(null, List.copyOf(faults));
    }
    return new Resolved(
        new ModelSettings(
            prompt, servers, timeout, Blank.toNull(def.model()), Blank.toNull(def.effort())),
        List.of());
  }

  private Path promptOf(ChannelDef def, List<Fault> faults) {
    String written = def.prompt() == null ? "" : def.prompt().strip();
    if (written.isEmpty() || written.indexOf('\0') >= 0) {
      faults.add(new Fault("prompt", "is missing, so nothing is asked"));
      return Path.of("");
    }
    Path file = paths.configFile().resolveSibling(written);
    if (!Files.isRegularFile(file)) {
      faults.add(new Fault("prompt", "is '" + written + "', not a file beside jagt.yml"));
    }
    return file;
  }

  private static List<String> serversOf(ChannelDef def, List<Fault> faults) {
    List<String> written = def.tools() == null ? List.of() : def.tools();
    if (written.stream().anyMatch(name -> name == null || name.isBlank())) {
      faults.add(new Fault("tools", "holds a blank MCP server name"));
      return List.of();
    }
    return written.stream().map(String::strip).toList();
  }

  private static Duration timeoutOf(ChannelDef def, List<Fault> faults) {
    if (def.timeout() == null || def.timeout().isBlank()) {
      return DEFAULT_TIMEOUT;
    }
    try {
      Duration timeout = DurationStyle.detectAndParse(def.timeout().strip(), ChronoUnit.SECONDS);
      if (!timeout.isPositive()) {
        faults.add(new Fault("timeout", "is '" + def.timeout() + "', not above zero"));
      }
      return timeout;
    } catch (IllegalArgumentException unreadable) {
      log.atDebug()
          .setMessage("model channel timeout unreadable")
          .addKeyValue("value", def.timeout())
          .setCause(unreadable)
          .log();
      faults.add(new Fault("timeout", "is '" + def.timeout() + "', not a duration such as 10m"));
      return DEFAULT_TIMEOUT;
    }
  }

  /** {@code settings} is null exactly when {@code faults} is not empty. */
  public record Resolved(@Nullable ModelSettings settings, List<Fault> faults) {}
}
