package dev.jagt.orchestrator.config.path;

import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.layout.Instance;
import java.nio.file.Path;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Which instance a launch is, and the folder a copy owns, both answered before any Spring context.
 */
public final class InstanceHome {

  private InstanceHome() {}

  /**
   * The instance a launch names, by argument or by {@code ORCHESTRATOR_INSTANCE}; unset is live.
   * Not from {@code jagt.yml}: that file's own place depends on the answer.
   */
  public static Instance named(String[] args, HostMachine host) {
    return Instance.of(rawName(args, host));
  }

  /** Why the named instance is refused, asked before {@link #named}, which throws for it. */
  public static Optional<String> refusal(String[] args, HostMachine host) {
    return Instance.problem(rawName(args, host));
  }

  private static @Nullable String rawName(String[] args, HostMachine host) {
    String named = OrchestratorRoot.named(args, "--orchestrator.instance=");
    return named != null ? named : host.env("ORCHESTRATOR_INSTANCE").orElse(null);
  }

  /** Everything a copy owns by default: its data folder and its config file. */
  public static Path of(Path home, Instance instance) {
    return home.resolve(".jagt")
        .resolve("instances")
        .resolve(instance.name())
        .toAbsolutePath()
        .normalize();
  }
}
