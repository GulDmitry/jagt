package dev.jagt.gradle.exec;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;

/** Finds a binary on a PATH string. */
public final class BinaryOnPath {

  private BinaryOnPath() {}

  /**
   * The binary's absolute path on {@code path}: a daemon resolves a bare name against the PATH it
   * was born with, which may lack what the build's PATH holds.
   */
  public static Optional<Path> onPath(String binary, String path) {
    return Arrays.stream((path == null ? "" : path).split(File.pathSeparator))
        .filter(dir -> !dir.isEmpty())
        .map(dir -> Path.of(dir, binary).toAbsolutePath())
        .filter(Files::isExecutable)
        .findFirst();
  }
}
