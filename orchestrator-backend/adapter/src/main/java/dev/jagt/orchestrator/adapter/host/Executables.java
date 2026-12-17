package dev.jagt.orchestrator.adapter.host;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * Two lookups a plain {@code PATH} search does not cover: a GUI-launched process inherits a PATH
 * with neither Homebrew prefix in it, and an application bundle's launcher lands in no bin
 * directory at all. A value with a separator, and a name nothing matched, come back untouched, so a
 * failure names what the human asked for.
 */
public final class Executables {

  /**
   * Homebrew (arm + intel), Nix/pkgsrc, then the distro locations Linux uses. Order = most specific
   * first.
   */
  private static final List<String> KNOWN_BIN_DIRS =
      List.of(
          "/opt/homebrew/bin", "/usr/local/bin", "/run/current-system/sw/bin", "/usr/bin", "/bin");

  private Executables() {}

  public static String resolve(@Nullable String configured) {
    return resolve(configured, applicationDirs(System.getProperty("user.home")));
  }

  public static String resolve(@Nullable String configured, List<Path> applicationDirs) {
    return resolve(
        configured,
        System.getenv("PATH"),
        System.getProperty("user.home"),
        SearchPath::isExecutableFile,
        applicationDirs);
  }

  static String resolve(
      @Nullable String configured, @Nullable String pathEnv, Predicate<Path> isExecutable) {
    return resolve(
        configured,
        pathEnv,
        System.getProperty("user.home"),
        isExecutable,
        applicationDirs(System.getProperty("user.home")));
  }

  static String resolve(
      @Nullable String configured,
      @Nullable String pathEnv,
      @Nullable String userHome,
      Predicate<Path> isExecutable,
      List<Path> applicationDirs) {
    String name = configured == null ? "" : configured.strip();
    if (name.isEmpty()) {
      return name;
    }
    if (name.contains("/")) {
      return name;
    }
    String onPath = SearchPath.firstMatch(SearchPath.split(pathEnv), name, isExecutable);
    if (onPath != null) {
      return onPath;
    }
    String known = SearchPath.firstMatch(KNOWN_BIN_DIRS, name, isExecutable);
    if (known != null) {
      return known;
    }
    String perUser = SearchPath.firstMatch(SearchPath.homeBinDirs(userHome), name, isExecutable);
    if (perUser != null) {
      return perUser;
    }
    String bundled = ApplicationBundles.find(name, applicationDirs, isExecutable);
    return bundled != null ? bundled : name;
  }

  /**
   * Where application bundles are installed: the system's, and the user's own when the home is
   * known.
   */
  public static List<Path> applicationDirs(@Nullable String userHome) {
    return userHome == null || userHome.isBlank()
        ? List.of(Path.of("/Applications"))
        : List.of(Path.of("/Applications"), Path.of(userHome, "Applications"));
  }

  /** True when {@link #resolve} found nothing and handed the bare name back. */
  public static boolean unresolved(@Nullable String resolved) {
    return resolved == null || resolved.isBlank() || !resolved.contains("/");
  }

  /**
   * Whether a bare name is on {@code PATH} — all a plain spawn looks at, none of the fallbacks
   * below.
   */
  public static boolean onPath(String name) {
    return onPath(name, System.getenv("PATH"), SearchPath::isExecutableFile);
  }

  static boolean onPath(String name, @Nullable String pathEnv, Predicate<Path> isExecutable) {
    return SearchPath.firstMatch(SearchPath.split(pathEnv), name, isExecutable) != null;
  }
}
