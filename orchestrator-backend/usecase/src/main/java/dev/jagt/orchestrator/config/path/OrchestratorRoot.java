package dev.jagt.orchestrator.config.path;

import dev.jagt.orchestrator.config.home.InstalledJar;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.layout.Instance;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * Resolves the orchestrator root: the install home of a jar run from {@code versions/<v>/}, else by
 * walking up from the launch directory to a committed marker. TWO are accepted, so the root does
 * not depend on whether the stdio bridge file is still there.
 */
public final class OrchestratorRoot {

  private static final List<String> ROOT_MARKERS =
      List.of("jagt.desktop.yml.dist", "mcp_client.js");

  private OrchestratorRoot() {}

  static Path chosen(@Nullable String override, Supplier<Path> fallback) {
    return override != null && !override.isBlank()
        ? Path.of(override).toAbsolutePath().normalize()
        : fallback.get();
  }

  /**
   * Answered WITHOUT a Spring context: a launch has to hand Spring that file before there is one.
   */
  public static Path configFileOutside(String[] args, HostMachine host) {
    String named = named(args, "--orchestrator.config-file=");
    String env = host.env("ORCHESTRATOR_CONFIG_FILE").orElse(null);
    String override = named != null ? named : env;
    if (override != null && !override.isBlank()) {
      return Path.of(override).toAbsolutePath().normalize();
    }
    Instance instance = InstanceHome.named(args, host);
    return instance.isLive()
        ? rootOutside(args, host).resolve("jagt.yml")
        : InstanceHome.of(host.home(), instance).resolve("jagt.yml");
  }

  static @Nullable String named(String[] args, String flag) {
    for (String arg : args) {
      if (arg.startsWith(flag)) {
        return arg.substring(flag.length());
      }
    }
    return null;
  }

  /** Answered WITHOUT a Spring context, as {@link #configFileOutside}. */
  public static Path dataOutside(String[] args, HostMachine host) {
    Instance instance = InstanceHome.named(args, host);
    return instance.isLive()
        ? liveData(rootOutside(args, host), host.home())
        : InstanceHome.of(host.home(), instance).resolve("data");
  }

  static Path underHome(Path home) {
    return home.resolve(".jagt").resolve("data").toAbsolutePath().normalize();
  }

  /** An existing {@code <root>/data} with a state stays in use; else the home's. */
  public static Path liveData(Path root, Path home) {
    Path inRoot = root.resolve("data");
    return Files.exists(inRoot.resolve("jagt").resolve("state.json")) ? inRoot : underHome(home);
  }

  /** The install home, where the jar's own files are placed; empty when the root is named. */
  public static Optional<Path> installedRootOutside(String[] args, HostMachine host) {
    return installedRoot(
        args,
        host.env("ORCHESTRATOR_ROOT").orElse(null),
        host.jar().map(Path::toString).orElse(""));
  }

  public static Optional<Path> installedRoot(
      String[] args, @Nullable String env, String classPath) {
    String named = named(args, "--orchestrator.root=");
    boolean chosen = (named != null && !named.isBlank()) || (env != null && !env.isBlank());
    return chosen ? Optional.empty() : InstalledJar.onClassPath(classPath).map(InstalledJar::root);
  }

  private static Path rootOutside(String[] args, HostMachine host) {
    String named = named(args, "--orchestrator.root=");
    String env = host.env("ORCHESTRATOR_ROOT").orElse(null);
    String root = named != null ? named : env;
    return root != null && !root.isBlank()
        ? Path.of(root).toAbsolutePath().normalize()
        : findRoot(host);
  }

  static Path findRoot(HostMachine host) {
    String env = host.env("ORCHESTRATOR_ROOT").orElse(null);
    if (env != null && !env.isBlank()) {
      return Path.of(env).toAbsolutePath().normalize();
    }
    Optional<InstalledJar> installed = host.jar().flatMap(InstalledJar::at);
    if (installed.isPresent()) {
      return installed.get().root();
    }
    Path start = host.workingDir().toAbsolutePath().normalize();
    for (Path dir = start; dir != null; dir = dir.getParent()) {
      for (String marker : ROOT_MARKERS) {
        if (Files.exists(dir.resolve(marker))) {
          return dir;
        }
      }
    }
    throw new IllegalStateException(
        "Cannot locate orchestrator root: none of "
            + ROOT_MARKERS
            + " found in "
            + start
            + " or any parent. Set ORCHESTRATOR_ROOT.");
  }
}
