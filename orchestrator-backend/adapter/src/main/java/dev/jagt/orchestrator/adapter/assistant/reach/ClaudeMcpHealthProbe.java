package dev.jagt.orchestrator.adapter.assistant.reach;

import dev.jagt.orchestrator.port.agent.mcp.McpHealth;
import dev.jagt.orchestrator.port.agent.mcp.McpVerdict;
import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServer;
import dev.jagt.orchestrator.port.agent.mcp.RequiredMcpServers;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.port.reach.ReachLost;
import dev.jagt.orchestrator.port.reach.ReachNeed;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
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

  private final Processes processes;
  private final ClaudeMcpSettings settings;
  private final RequiredMcpServers required;
  private final Reach reach;
  private final HostMachine host;

  private Optional<List<ListedServer>> last = Optional.empty();
  private long lastAt;
  private List<RequiredMcpServer> judgedSet = List.of();

  @Override
  public synchronized McpVerdict verdict() {
    if (Thread.currentThread().isInterrupted()) {
      log.atWarn().setMessage("mcp probe skipped").addKeyValue("cause", "thread interrupted").log();
      return McpVerdict.unknown();
    }
    List<RequiredMcpServer> named = required.all();
    if (named.isEmpty()) {
      clearStanding(Set.of());
      return McpVerdict.noneNamed();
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
      return McpVerdict.unknown();
    }
    if (!named.equals(judgedSet)) {
      judgedSet = named;
      lastAt = 0;
    }
    return listed().map(all -> judged(named, all)).orElseGet(McpVerdict::unknown);
  }

  @Override
  public synchronized McpVerdict verdictNow() {
    lastAt = 0;
    return verdict();
  }

  private McpVerdict judged(List<RequiredMcpServer> named, List<ListedServer> all) {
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
    return down.isEmpty() ? McpVerdict.noneDown() : McpVerdict.down(down);
  }

  private String statusOf(String server, List<ListedServer> all) {
    if (settings.disables(server)) {
      return "disabled";
    }
    return all.stream()
        .filter(listed -> listed.name().equals(server))
        .map(ListedServer::status)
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
  public synchronized Reading<List<String>> servers() {
    return listed()
        .<Reading<List<String>>>map(all ->
            new Reading.Read<>(
                all.stream()
                    .map(ListedServer::name)
                    .filter(name -> !settings.disables(name))
                    .toList()))
        .orElseGet(() -> new Reading.Unreadable<>(Observation.Cause.FAILED));
  }

  private Optional<List<ListedServer>> listed() {
    if (lastAt != 0 && System.nanoTime() - lastAt < FRESH_FOR.toNanos()) {
      return last;
    }
    last = probe();
    lastAt = System.nanoTime();
    return last;
  }

  private Optional<List<ListedServer>> probe() {
    String command = settings.command();
    Processes.Result result;
    try {
      result = processes.run(host.temp(), TIMEOUT, List.of(command, "mcp", "list"));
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
    List<ListedServer> servers =
        result.stdout().lines().map(ListedServer::parse).flatMap(Optional::stream).toList();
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
}
