package fitness.gradle.check;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportedItemsCheckTest {

  @TempDir private Path project;

  @Test
  void readsTheReportItsTaskWritesWhenTheConfigurationCacheIsOn() throws IOException {
    String output =
        new TestFitnessBuildBuilder(project)
            .row(
                "report: { engine: tool, tool: gradle, task: writeReport, glob: build/report.txt, "
                    + "measure: families-per-class, governs: count, max: 2 }")
            .reportingTask()
            .build()
            .withArguments("fitness-report", "--configuration-cache")
            .build()
            .getOutput();

    assertThat(output).contains("fitness: report: value 2, max 2").contains("BUILD SUCCESSFUL");
  }
}
