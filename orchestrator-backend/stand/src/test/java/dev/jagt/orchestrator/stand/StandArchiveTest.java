package dev.jagt.orchestrator.stand;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StandArchiveTest {

  @TempDir private Path directory;

  @AfterEach
  void clearReportProperty() {
    System.clearProperty("stand.report");
  }

  @Test
  void standardArchiveAppendsTheResultToTheReportNamedByTheProperty() throws Exception {
    Path report = directory.resolve("report.txt");
    System.setProperty("stand.report", report.toString());

    StandArchive.standard(
            new StandConsole(new PrintStream(OutputStream.nullOutputStream(), false, UTF_8)))
        .report()
        .accept("happy-path/judge", "passed");

    assertThat(Files.readAllLines(report)).containsExactly("happy-path/judge passed");
  }
}
