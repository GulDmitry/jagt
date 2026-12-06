package dev.jagt.orchestrator.service.git;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class Directories {

  private Directories() {}

  /**
   * Symlinked temp and home directories are the norm, and git answers with the path they resolve
   * to.
   */
  static boolean sameDirectory(Path one, Path other) {
    try {
      return Files.isSameFile(one, other);
    } catch (IOException _) {
      return one.toAbsolutePath().normalize().equals(other.toAbsolutePath().normalize());
    }
  }

  static Path real(Path path) {
    try {
      return path.toRealPath();
    } catch (IOException _) {
      return path.toAbsolutePath().normalize();
    }
  }
}
