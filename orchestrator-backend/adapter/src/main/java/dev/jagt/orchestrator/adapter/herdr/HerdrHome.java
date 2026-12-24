package dev.jagt.orchestrator.adapter.herdr;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.PortFailure;
import dev.jagt.orchestrator.port.host.HostMachine;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Where herdr keeps its sessions, and the command lines that reach one. */
@Service
@ConditionalOnProperty(name = "orchestrator.multiplexer", havingValue = "herdr")
@RequiredArgsConstructor
public class HerdrHome {

  private static final String SHIPPED_CONFIG = "/herdr/config.toml";
  private static final String CONFIG_FILE = "jagt-config.toml";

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
    return folder().resolve("sessions").resolve(session).resolve("herdr.sock");
  }

  /** Writes the config jagt ships where its herdr reads it, beside the user's untouched own. */
  public void writeConfig() {
    Path target = config();
    try (InputStream shipped = HerdrHome.class.getResourceAsStream(SHIPPED_CONFIG)) {
      Files.createDirectories(target.getParent());
      Files.copy(
          Objects.requireNonNull(shipped, SHIPPED_CONFIG),
          target,
          StandardCopyOption.REPLACE_EXISTING);
    } catch (IOException unwritable) {
      throw new PortFailure("herdr config not written to " + target, unwritable);
    }
  }

  Path config() {
    return folder().resolve(CONFIG_FILE);
  }

  private Path folder() {
    return override().orElseGet(() -> host.home().resolve(".config").resolve("herdr"));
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
    List<String> argv = new ArrayList<>(List.of("env"));
    override().ifPresent(home -> argv.add("XDG_CONFIG_HOME=" + home.getParent()));
    argv.add("HERDR_CONFIG_PATH=" + config());
    return argv;
  }
}
