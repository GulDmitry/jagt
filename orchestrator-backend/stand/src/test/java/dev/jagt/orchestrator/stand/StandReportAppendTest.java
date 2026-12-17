package dev.jagt.orchestrator.stand;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StandReportAppendTest {

  @TempDir private Path directory;

  private final StandReport reports =
      new StandReport(
          new StandConsole(new PrintStream(OutputStream.nullOutputStream(), false, UTF_8)));

  @Test
  void runsResultIsAppendedToTheReportFileNamedByTheProperty() throws Exception {
    Path report = directory.resolve("out/report.txt");

    reports.append(report.toString(), "happy-path/judge", "passed");
    reports.append(report.toString(), "happy-path/judge", "failed");

    assertThat(Files.readAllLines(report))
        .containsExactly("happy-path/judge passed", "happy-path/judge failed");
  }

  @Test
  void nothingIsWrittenWhenNoReportIsNamed() {
    reports.append(" ", "happy-path/judge", "passed");

    assertThat(directory).isEmptyDirectory();
  }

  @Test
  void reportThatCannotBeWrittenDoesNotFailTheRun() throws Exception {
    Path file = Files.writeString(directory.resolve("file"), "x");

    reports.append(file.resolve("report.txt").toString(), "happy-path/judge", "passed");

    assertThat(file).hasContent("x");
  }
}
