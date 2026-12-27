package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;

import fitness.core.run.Evaluation;
import fitness.core.run.Report;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FitnessStandEntriesTest {

  @Test
  @Tag("scenario:stand-engines/a-test-names-a-stand-entry")
  void testOutsideTheStandGroupCallingOneStandEntryFailsNamingItsFile(@TempDir Path root)
      throws IOException {
    String row =
        Files.readAllLines(Path.of("../fitness.yml")).stream()
            .filter(line -> line.contains("tests-never-start-a-stand-run:"))
            .findFirst()
            .orElseThrow()
            .strip();
    Path source = root.resolve("backend/stand/src/test/java/p/CleanupTest.java");
    Files.createDirectories(source.getParent());
    Files.writeString(
        source,
        """
        class CleanupTest {
          void cleans() {
            StandLauncher.%s();
          }
        }
        """
            .formatted("standard"));
    Path config = root.resolve("fitness.yml");
    Files.writeString(
        config,
        """
        schema: 1
        project: { root: backend, basePackage: p, sourceSets: all }
        technical: { maintainability: { testability: { %s } } }
        """
            .formatted(row));

    var loaded = Evaluation.load(config);
    var standRow = loaded.config().functions().getFirst();
    var report = new Report(standRow, loaded.measure(standRow));

    assertThat(report.failure())
        .hasValueSatisfying(failure ->
            assertThat(failure).contains("tests-never-start-a-stand-run", "CleanupTest.java"));
  }

  @Test
  @Tag("scenario:stand-engines/a-test-names-a-stand-entry")
  void standGroupSuiteCallingOneStandEntryPasses(@TempDir Path root) throws IOException {
    String row =
        Files.readAllLines(Path.of("../fitness.yml")).stream()
            .filter(line -> line.contains("tests-never-start-a-stand-run:"))
            .findFirst()
            .orElseThrow()
            .strip();
    Path source = root.resolve("backend/stand/src/stand/java/p/HappyPathStandTest.java");
    Files.createDirectories(source.getParent());
    Files.writeString(
        source,
        """
        class HappyPathStandTest {
          void runs() {
            StandRun.%s("happy", null);
          }
        }
        """
            .formatted("start"));
    Path unit = root.resolve("backend/stand/src/test/java/p/CleanTest.java");
    Files.createDirectories(unit.getParent());
    Files.writeString(unit, "class CleanTest {}");
    Path config = root.resolve("fitness.yml");
    Files.writeString(
        config,
        """
        schema: 1
        project: { root: backend, basePackage: p, sourceSets: all }
        technical: { maintainability: { testability: { %s } } }
        """
            .formatted(row));

    var loaded = Evaluation.load(config);
    var standRow = loaded.config().functions().getFirst();
    var report = new Report(standRow, loaded.measure(standRow));

    assertThat(report.failure()).isEmpty();
  }
}
