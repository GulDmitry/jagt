package fitness.core;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * {@code modules} maps each Gradle module's directory name to the full package patterns other
 * modules may reference, {@code ..} for every package; {@code contexts} maps each home's name to
 * its {@link Context}.
 */
public record Project(
    Path root,
    String basePackage,
    List<String> sourceSets,
    Map<String, List<String>> modules,
    Map<String, Context> contexts) {

  /**
   * One home of the project's code: its {@code kind}, the package patterns it owns and the
   * capabilities it holds. {@code a.b} names package {@code a.b} only, {@code a.b..} names it and
   * every package below.
   */
  public record Context(String kind, List<String> packages, List<String> capabilities) {

    public static final Set<String> KINDS =
        Set.of("core", "supporting", "generic", "layer", "family", "kernel");

    public Context {
      if (!KINDS.contains(kind)) {
        throw new IllegalArgumentException("unknown context kind: " + kind);
      }
      packages = List.copyOf(packages);
      capabilities = List.copyOf(capabilities);
      if (packages.stream().anyMatch(String::isBlank)
          || capabilities.stream().anyMatch(String::isBlank)) {
        throw new IllegalArgumentException("blank pattern in context of kind " + kind);
      }
    }
  }
}
