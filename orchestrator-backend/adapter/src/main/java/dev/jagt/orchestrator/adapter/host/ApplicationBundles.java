package dev.jagt.orchestrator.adapter.host;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

/**
 * The launcher an application bundle holds, found under the directories bundles are installed in.
 */
final class ApplicationBundles {

  private static final String BUNDLE_SUFFIX = ".app";

  private ApplicationBundles() {}

  /**
   * Not an {@code if macos}: a system without bundles holds none, and the search costs one listing.
   */
  static @Nullable String find(
      String name, List<Path> applicationDirs, Predicate<Path> isExecutable) {
    return applicationDirs.stream()
        .flatMap(appDir -> bundlesIn(appDir).stream())
        .map(bundle -> bundle.resolve("Contents").resolve("MacOS").resolve(name))
        .filter(isExecutable)
        .map(Path::toString)
        .findFirst()
        .orElse(null);
  }

  private static List<Path> bundlesIn(Path appDir) {
    if (!Files.isDirectory(appDir)) {
      return List.of();
    }
    try (var entries = Files.list(appDir)) {
      return entries
          .filter(entry -> entry.getFileName().toString().endsWith(BUNDLE_SUFFIX))
          .toList();
    } catch (IOException _) {
      return List.of();
    }
  }
}
