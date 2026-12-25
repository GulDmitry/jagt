package dev.jagt.orchestrator.port.host;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** What the machine jagt runs on says about itself. */
public interface HostMachine {

  String osName();

  Path home();

  /** The directory the JVM was started in. */
  Path workingDir();

  /** The directory the machine keeps its temporary files in. */
  Path temp();

  /** The folders under the home where the machine's build and cluster tools keep their state. */
  List<Path> toolStateDirs();

  Optional<String> env(String name);

  boolean onPath(String name);

  /**
   * The path of a bare name found beside the usual install locations; the name itself where nothing
   * matched.
   */
  String resolve(String name);

  /**
   * Where application bundles are installed, system-wide first; a code viewer's launcher sits
   * inside one.
   */
  List<Path> applicationDirs();

  /**
   * The one jar this JVM was started from; empty when it runs from a directory or several entries.
   */
  Optional<Path> jar();

  /** What the machine grants jagt and its children and what they use now, read at each call. */
  Limits limits();

  /** A field is empty where the machine sets no limit or does not say. */
  record Limits(
      Optional<Long> memoryLimitBytes,
      Optional<Long> memoryUsedBytes,
      Optional<Double> processors) {}
}
