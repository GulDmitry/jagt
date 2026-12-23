package dev.jagt.gradle.exec;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BinaryOnPathTest {

  @TempDir private Path tree;

  @Test
  void binaryResolvesToItsAbsolutePathWhenOnlyTheLastPathDirectoryHoldsIt() throws IOException {
    Files.createDirectories(tree.resolve("first"));
    Files.createDirectories(tree.resolve("second"));
    Files.writeString(tree.resolve("first/shellcheck"), "not executable");
    Files.writeString(tree.resolve("second/shellcheck"), "#!/bin/sh\n");
    tree.resolve("second/shellcheck").toFile().setExecutable(true);

    Optional<Path> binary =
        BinaryOnPath.onPath("shellcheck", tree.resolve("first") + ":" + tree.resolve("second"));

    assertThat(binary).contains(tree.resolve("second/shellcheck"));
  }

  @Test
  void binaryIsMissingWhenNoPathDirectoryHoldsIt() {
    assertThat(BinaryOnPath.onPath("shellcheck", tree.toString())).isEmpty();
  }
}
