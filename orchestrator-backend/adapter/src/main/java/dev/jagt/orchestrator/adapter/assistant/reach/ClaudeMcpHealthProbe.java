package dev.jagt.orchestrator.adapter.assistant.reach;

import dev.jagt.orchestrator.adapter.ProcessRunner;
import dev.jagt.orchestrator.port.agent.McpHealth;
import dev.jagt.orchestrator.port.agent.McpVerdict;
import dev.jagt.orchestrator.port.agent.RequiredMcpServer;
import dev.jagt.orchestrator.port.agent.RequiredMcpServers;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.OneLine;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * A model whose tool never loaded answers "does not exist" exactly like a host whose item is gone.
 * Empty is NOT established and never "nothing is down" — a probe that could not run would otherwise
 * clear the failure it was called to explain. Only the servers a seam names are judged.
 */
@Component
@RequiredArgsConstructor
@Slf4j
class ClaudeMcpHealthProbe implements McpHealth {

  /** A human waits behind this on a refusal, and the probe measured ~9s here. */
  private static final Duration TIMEOUT = Duration.ofSeconds(25);

  /**
   * Every probe starts every configured server, so asking again this soon costs seconds and learns
   * nothing.
   */
  private static final Duration FRESH_FOR = Duration.ofMinutes(2);

  /** The CLI's word for a server that is up. */
  private static final String CONNECTED = "Connected";

  static final String DRIVER = "claude-mcp";

  private final ProcessRunner processRunner;
  private final ClaudeMcpSettings settings;
  private final RequiredMcpServers required;
  private final Reach reach;
  private final HostMachine host;

  private Optional<List<Server>> last = Optional.empty();
  private long lastAt;
  private List<RequiredMcpServer> judgedSet = List.of();

  @Override
  public synchronized McpVerdict verdict() {
    if (Thread.currentThread().isInterrupted()) {
      log.atWarn().setMessage("mcp probe skipped").addKeyValue("cause", "thread interrupted").log();
      return new McpVerdict.Unknown();
    }
    List<RequiredMcpServer> named = required.all();
    if (named.isEmpty()) {
      clearStanding(Set.of());
      return new McpVerdict.NoneNamed();
    }
    // `claude mcp list` takes neither --mcp-config nor --strict-mcp-config, so with a declared set
    // it reports the servers of a resolution the read never used.
    if (settings.pinsServers()) {
      log.atWarn()
          .setMessage("mcp probe skipped")
          .addKeyValue("cause", "orchestrator.assistant.mcp-config set")
          .addKeyValue("effect", "a failed read gets no server verdict")
          .addKeyValue("fix", settings.declaringFix())
          .log();
      return new McpVerdict.Unknown();
    }
    if (!named.equals(judgedSet)) {
      judgedSet = named;
      lastAt = 0;
    }
    return listed().<McpVerdict>map(all -> judged(named, all)).orElseGet(McpVerdict.Unknown::new);
  }

  @Override
  public synchronized McpVerdict verdictNow() {
    lastAt = 0;
    return verdict();
  }

  private McpVerdict judged(List<RequiredMcpServer> named, List<Server> all) {
    Map<String, List<RequiredMcpServer>> byServer =
        named.stream()
            .collect(
                Collectors.groupingBy(
                    RequiredMcpServer::server, LinkedHashMap::new, Collectors.toList()));
    List<String> down = new ArrayList<>();
    byServer.forEach((server, seams) -> {
      String status = statusOf(server, all);
      if (CONNECTED.equals(status)) {
        reach.reached(DRIVER, server);
        return;
      }
      down.add(server + " (" + status + ")");
      reach.lost(lost(server, seams, status));
    });
    clearStanding(byServer.keySet());
    return down.isEmpty() ? new McpVerdict.NoneDown() : new McpVerdict.Down(down);
  }

  private String statusOf(String server, List<Server> all) {
    if (settings.disables(server)) {
      return "disabled";
    }
    return all.stream()
        .filter(listed -> listed.name().equals(server))
        .map(Server::status)
        .findFirst()
        .orElse("not listed");
  }

  private ReachLost lost(String server, List<RequiredMcpServer> seams, String status) {
    String needs =
        seams.stream()
            .map(
                seam -> seam.project().isBlank() ? seam.seam() : seam.seam() + " " + seam.project())
            .distinct()
            .collect(Collectors.joining(", "));
    ReachNeed need =
        seams.stream().anyMatch(RequiredMcpServer::holdsWork)
            ? ReachNeed.NEEDED
            : ReachNeed.OPTIONAL;
    return new ReachLost(
            DRIVER,
            server,
            List.of(settings.command()),
            "MCP server down: " + server + " (" + status + "), read through by " + needs)
        .withNeed(need);
  }

  /** A mark of a server no seam names any more, the pre-seam one included, ends here. */
  private void clearStanding(Set<String> named) {
    reach.standing().stream()
        .filter(lost -> DRIVER.equals(lost.driver()) && !named.contains(lost.host()))
        .forEach(lost -> reach.reached(lost.scope().project(), DRIVER, lost.host()));
  }

  /**
   * Every server the human's own configuration lists, by name; empty where the CLI could not say.
   */
  @Override
  public synchronized Optional<List<String>> servers() {
    return listed()
        .map(all ->
            all.stream().map(Server::name).filter(name -> !settings.disables(name)).toList());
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
    String command = settings.command();
    Processes.Result result;
    try {
      result = processRunner.run(host.temp(), TIMEOUT, List.of(command, "mcp", "list"));
    } catch (Processes.Stopped _) {
      log.atInfo()
          .setMessage("mcp probe stopped with jagt")
          .addKeyValue("cmd", command + " mcp list")
          .addKeyValue("effect", "no verdict, the next start asks again")
          .log();
      return Optional.empty();
    } catch (Processes.CommandFailed e) {
      log.atError()
          .setMessage("mcp probe failed")
          .addKeyValue("cmd", command + " mcp list")
          .addKeyValue("cause", e.toString())
          .log();
      return Optional.empty();
    }
    if (result.exitCode() != 0) {
      log.atError()
          .setMessage("mcp probe failed")
          .addKeyValue("cmd", command + " mcp list")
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
          .addKeyValue("cmd", command + " mcp list")
          .addKeyValue("cause", OneLine.clipped(result.stdout()))
          .log();
      return Optional.empty();
    }
    return Optional.of(servers);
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

  private record Server(String name, String status) {}
}
