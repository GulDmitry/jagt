package dev.jagt.orchestrator.adapter.assistant.reach;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.adapter.agent.ClaudeProperties;
import dev.jagt.orchestrator.config.AssistantProperties;
import dev.jagt.orchestrator.port.agent.McpHealth;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.service.OneLine;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * A model whose tool never loaded answers "does not exist" exactly like a host whose item is gone.
 * Empty is NOT established and never "nothing is down" — a probe that could not run would otherwise
 * clear the failure it was called to explain.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class ClaudeMcpHealthProbe implements McpHealth {

  /** A human waits behind this on a refusal, and the probe measured ~9s here. */
  private static final Duration TIMEOUT = Duration.ofSeconds(25);

  /**
   * A warning line, not an inventory: an install with 20 servers must not push the read's url off
   * screen.
   */
  private static final int MAX_LISTED = 8;

  /**
   * Every probe starts every configured server, so asking again this soon costs seconds and learns
   * nothing.
   */
  private static final Duration FRESH_FOR = Duration.ofMinutes(2);

  /** The CLI's word for a server that is up. */
  private static final String CONNECTED = "Connected";

  private static final String MCP_PREFIX = "mcp__";

  static final String DRIVER = "claude-mcp";
  static final String HOST = "mcp";

  private final ProcessRunner processRunner;
  private final ClaudeProperties claude;
  private final AssistantProperties assistant;
  private final Reach reach;
  private final HostMachine host;

  private Optional<List<Server>> last = Optional.empty();
  private long lastAt;

  @Override
  public synchronized Optional<List<String>> brokenServers() {
    if (Thread.currentThread().isInterrupted()) {
      log.atWarn().setMessage("mcp probe skipped").addKeyValue("cause", "thread interrupted").log();
      return Optional.empty();
    }
    // `claude mcp list` takes neither --mcp-config nor --strict-mcp-config, so with a declared set
    // it
    // reports the servers of a resolution the read never used.
    if (!assistant.mcpConfig().isBlank()) {
      log.atWarn()
          .setMessage("mcp probe skipped")
          .addKeyValue("cause", "orchestrator.assistant.mcp-config set")
          .addKeyValue("effect", "a failed read gets no server verdict")
          .addKeyValue(
              "fix",
              claude.command()
                  + " --strict-mcp-config --mcp-config "
                  + assistant.mcpConfig()
                  + " --setting-sources "
                  + assistant.settingSources()
                  + ", then /mcp: a declared server carries its own login")
          .log();
      return Optional.empty();
    }
    Optional<List<String>> broken =
        listed().map(all -> broken(all.stream().filter(this::needed).toList()));
    broken.ifPresent(this::reported);
    return broken;
  }

  private boolean needed(Server server) {
    List<String> named =
        assistant.allowedTools().stream()
            .filter(tool -> tool.startsWith(MCP_PREFIX))
            .map(tool -> tool.substring(MCP_PREFIX.length()).split("__", 2)[0])
            .toList();
    String toolPrefix = server.name().replaceAll("[^A-Za-z0-9_-]", "_");
    return named.isEmpty()
        || named.stream().anyMatch(glob -> toolPrefix.matches(glob.replace("*", ".*")));
  }

  @Override
  public synchronized Optional<List<String>> brokenServersNow() {
    lastAt = 0;
    return brokenServers();
  }

  private void reported(List<String> broken) {
    if (broken.isEmpty()) {
      reach.reached(DRIVER, HOST);
      return;
    }
    reach.lost(
        new ReachLost(
            DRIVER,
            HOST,
            List.of(claude.command()),
            "MCP server down: " + String.join(", ", broken)));
  }

  /**
   * Every server the human's own configuration lists, by name; empty where the CLI could not say.
   */
  @Override
  public synchronized Optional<List<String>> servers() {
    return listed().map(all -> all.stream().map(Server::name).toList());
  }

  private Optional<List<Server>> listed() {
    if (lastAt != 0 && System.nanoTime() - lastAt < FRESH_FOR.toNanos()) {
      return last;
    }
    last = probe();
    lastAt = System.nanoTime();
    return last;
  }

  private Optional<List<Server>> probe() {
    Processes.Result result;
    try {
      result = processRunner.run(host.temp(), TIMEOUT, List.of(claude.command(), "mcp", "list"));
    } catch (Processes.Stopped _) {
      log.atInfo()
          .setMessage("mcp probe stopped with jagt")
          .addKeyValue("cmd", claude.command() + " mcp list")
          .addKeyValue("effect", "no verdict, the next start asks again")
          .log();
      return Optional.empty();
    } catch (Processes.CommandFailed e) {
      log.atError()
          .setMessage("mcp probe failed")
          .addKeyValue("cmd", claude.command() + " mcp list")
          .addKeyValue("cause", e.toString())
          .log();
      return Optional.empty();
    }
    if (result.exitCode() != 0) {
      log.atError()
          .setMessage("mcp probe failed")
          .addKeyValue("cmd", claude.command() + " mcp list")
          .addKeyValue("exit", result.exitCode())
          .addKeyValue(
              "cause",
              OneLine.clipped(result.stderr().isBlank() ? result.stdout() : result.stderr()))
          .log();
      return Optional.empty();
    }
    List<Server> servers =
        result
            .stdout()
            .lines()
            .map(ClaudeMcpHealthProbe::serverAndStatus)
            .flatMap(Optional::stream)
            .toList();
    // No server line at all: answering "nothing is down" would clear the failure that was asked
    // about.
    if (servers.isEmpty()) {
      log.atError()
          .setMessage("mcp probe listed no server")
          .addKeyValue("cmd", claude.command() + " mcp list")
          .addKeyValue("cause", OneLine.clipped(result.stdout()))
          .log();
      return Optional.empty();
    }
    return Optional.of(
        servers.stream().filter(server -> !claude.disablesServer(server.name())).toList());
  }

  private static List<String> broken(List<Server> servers) {
    List<String> broken =
        servers.stream()
            .filter(server -> !CONNECTED.equals(server.status()))
            .map(Server::toString)
            .toList();
    if (broken.size() <= MAX_LISTED) {
      return broken;
    }
    List<String> capped = new ArrayList<>(broken.subList(0, MAX_LISTED));
    capped.add("and " + (broken.size() - MAX_LISTED) + " more");
    return capped;
  }

  /**
   * A server line reads {@code <name>: <how it starts> - <marker> <verdict> — <detail>}, or it is
   * not one.
   */
  private static Optional<Server> serverAndStatus(String line) {
    int named = line.indexOf(": ");
    int verdictAt = markedVerdict(line);
    if (named < 0 || verdictAt < named) {
      return Optional.empty();
    }
    String verdict = line.substring(verdictAt + 3).trim();
    int detail = verdict.indexOf(" — ");
    String status = detail < 0 ? verdict : verdict.substring(0, detail);
    return Optional.of(
        new Server(line.substring(0, named), status.trim().replaceFirst("^[^\\p{L}]+", "")));
  }

  /**
   * The tick / cross / bang the CLI prints is what separates a server line from any other line
   * carrying {@code " - "}, a failure detail included.
   */
  private static int markedVerdict(String line) {
    for (int at = line.lastIndexOf(" - "); at >= 0; at = line.lastIndexOf(" - ", at - 1)) {
      String rest = line.substring(at + 3).stripLeading();
      if (!rest.isEmpty() && !Character.isLetterOrDigit(rest.charAt(0))) {
        return at;
      }
    }
    return -1;
  }

  private record Server(String name, String status) {

    @Override
    public String toString() {
      return name + " (" + status + ")";
    }
  }
}
