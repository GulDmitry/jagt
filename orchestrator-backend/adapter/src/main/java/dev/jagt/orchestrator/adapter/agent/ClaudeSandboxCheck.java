package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * On Linux Claude's sandbox is bubblewrap with socat relaying its network, neither of which ships
 * with the OS.
 */
@Component
@ConditionalOnProperty(
    name = "orchestrator.agent.cli",
    havingValue = "claude",
    matchIfMissing = true)
@ConditionalOnProperty(prefix = "orchestrator", name = "platform", havingValue = "linux")
@RequiredArgsConstructor
public class ClaudeSandboxCheck implements StartupCheck {

  private static final List<String> LINUX_BINARIES = List.of("bwrap", "socat");

  private final ConfigService configService;
  private final HostMachine host;

  @Override
  public List<Problem> problems() {
    if (!configService.load().agent().sandboxOrDefault().enabledOrDefault()) {
      return List.of();
    }
    List<String> missing = LINUX_BINARIES.stream().filter(name -> !host.onPath(name)).toList();
    return missing.isEmpty()
        ? List.of()
        : List.of(
            new Problem(
                "orchestrator.agent.sandbox.enabled",
                "orchestrator.agent.sandbox: "
                    + String.join(" and ", missing)
                    + " not on PATH, and a session's shell runs inside"
                    + " bubblewrap. Install the packages bubblewrap and socat, or"
                    + " set orchestrator.agent.sandbox.enabled: false."));
  }
}
