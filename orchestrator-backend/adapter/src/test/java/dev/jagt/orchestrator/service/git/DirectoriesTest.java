package dev.jagt.orchestrator.service.git;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DirectoriesTest {

  @Test
  void readsTwoSpellingsOfPathThatDoesNotExistAsTheSameDirectory(@TempDir Path dir) {
    boolean same = Directories.sameDirectory(dir.resolve("a/../missing"), dir.resolve("missing"));

    assertThat(same).isTrue();
  }

  @Test
  void readsTwoDifferentPathsThatDoNotExistAsDifferentDirectories(@TempDir Path dir) {
    boolean same = Directories.sameDirectory(dir.resolve("one"), dir.resolve("other"));

    assertThat(same).isFalse();
  }
}
