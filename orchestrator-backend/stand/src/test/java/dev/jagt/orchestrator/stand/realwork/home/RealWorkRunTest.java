package dev.jagt.orchestrator.stand.realwork.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.jagt.orchestrator.stand.StandFailure;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RealWorkRunTest {

  @TempDir private Path dir;

  @Test
  void refusesUnknownCaseNamingItAndWritesNoRecord() {
    Path record = dir.resolve("out/record.md");

    assertThatThrownBy(() ->
            RealWorkRun.main(new String[] {"no-such-case", "server", "dry", record.toString()}))
        .isInstanceOf(StandFailure.class)
        .hasMessageContaining("no-such-case");
    assertThat(Files.exists(record)).isFalse();
  }
}
