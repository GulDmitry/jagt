package dev.jagt.orchestrator.port.agent;

import java.nio.file.Path;
import java.util.List;

/**
 * Where a session's shell may write and which hosts it may reach. {@code excludedCommands} run
 * outside it, for a CLI whose sandbox lets a command reach only the web; {@code outsideAllowed}
 * lets the session ask to run one more outside it; {@code weakNetwork} is the CLI's weaker network
 * isolation, which keeps the OS trust store open for a TLS client.
 */
public record Sandbox(
    boolean enabled,
    List<Path> writable,
    List<String> excludedCommands,
    List<String> allowedDomains,
    boolean outsideAllowed,
    boolean weakNetwork) {

  public static final List<String> EVERY_DOMAIN = List.of("*");

  public Sandbox {
    writable = List.copyOf(writable);
    excludedCommands = List.copyOf(excludedCommands);
    allowedDomains = List.copyOf(allowedDomains);
  }

  public static Sandbox off() {
    return new Sandbox(false, List.of(), List.of(), List.of(), false, false);
  }

  public static Sandbox on(List<Path> writable, List<String> excludedCommands) {
    return new Sandbox(true, writable, excludedCommands, EVERY_DOMAIN, true, true);
  }

  public Sandbox withNetwork(
      List<String> allowedDomains, boolean outsideAllowed, boolean weakNetwork) {
    return new Sandbox(
        enabled, writable, excludedCommands, allowedDomains, outsideAllowed, weakNetwork);
  }
}
