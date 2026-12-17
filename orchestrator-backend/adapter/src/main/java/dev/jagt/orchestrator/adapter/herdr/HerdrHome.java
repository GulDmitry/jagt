package dev.jagt.orchestrator.adapter.herdr;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.host.HostMachine;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Where herdr keeps its sessions, and the command lines that reach one. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrHome {

  private final HostMachine host;
  private final HerdrProperties properties;

  /** The herdr CLI for the named session in the configured home, its arguments after. */
  public List<String> argv(String session, String... args) {
    List<String> argv = inHome();
    argv.addAll(List.of(Executables.resolve(properties.command()), "--session", session));
    argv.addAll(List.of(args));
    return argv;
  }

  /** The argv showing the session on a screen. */
  public List<String> attachCommand(String session) {
    List<String> argv = inHome();
    argv.addAll(List.of(Executables.resolve(properties.command()), "session", "attach", session));
    return argv;
  }

  Path socket(String session) {
    Path home = override().orElseGet(() -> host.home().resolve(".config").resolve("herdr"));
    return home.resolve("sessions").resolve(session).resolve("herdr.sock");
  }

  private Optional<Path> override() {
    String configured = properties.home();
    if (configured.isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(
        configured.startsWith("~/")
            ? host.home().resolve(configured.substring(2))
            : Path.of(configured));
  }

  private List<String> inHome() {
    List<String> argv = new ArrayList<>();
    override()
        .ifPresent(home -> argv.addAll(List.of("env", "XDG_CONFIG_HOME=" + home.getParent())));
    return argv;
  }
}
