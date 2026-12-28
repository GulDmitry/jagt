package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TimeoutTest {

  @Test
  @Tag("scenario:test-selection/the-host-has-only-gtimeout")
  void resolvesTimeoutWhenBothBinariesAreOnPath(@TempDir Path bin) throws Exception {
    Files.createFile(bin.resolve("timeout")).toFile().setExecutable(true);
    Files.createFile(bin.resolve("gtimeout")).toFile().setExecutable(true);

    assertThat(Timeout.on(bin.toString()).limit(600)).isEqualTo("timeout 600 ");
  }

  @Test
  @Tag("scenario:test-selection/the-host-has-only-gtimeout")
  void resolvesGtimeoutWhenTimeoutIsMissing(@TempDir Path bin) throws Exception {
    Files.createFile(bin.resolve("gtimeout")).toFile().setExecutable(true);

    assertThat(Timeout.on(bin.toString()).limit(900)).isEqualTo("gtimeout 900 ");
  }

  @Test
  @Tag("scenario:test-selection/the-host-has-neither-binary")
  void printsNoPrefixWhenNeitherBinaryIsOnPath(@TempDir Path bin) {
    Timeout timeout = Timeout.on(bin.toString());

    assertThat(timeout.missing()).isTrue();
    assertThat(timeout.limit(600)).isEmpty();
  }
}
