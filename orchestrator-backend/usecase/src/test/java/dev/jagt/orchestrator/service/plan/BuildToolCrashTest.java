package dev.jagt.orchestrator.service.plan;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class BuildToolCrashTest {

  @Test
  void namesTheExceptionLineWhereTheBuildToolFailedOnItsOwnFilesAndNoTestFailed() {
    String output =
        """
        * What went wrong:
        Execution failed for task ':test'.
        > java.nio.file.NoSuchFileException: /wt/build/test-results/test/binary/output.bin
        BUILD FAILED in 4s\
        """;

    Optional<String> error = BuildToolCrash.error(output);

    assertThat(error)
        .contains(
            "java.nio.file.NoSuchFileException: /wt/build/test-results/test/binary/output.bin");
  }

  @Test
  void namesNoErrorWhereOneTestFailedBesideTheException() {
    String output =
        """
        PayTest > refuses() FAILED
            java.nio.file.NoSuchFileException: /wt/fixture.json
        1 test completed, 1 failed\
        """;

    assertThat(BuildToolCrash.error(output)).isEmpty();
  }

  @Test
  void namesNoErrorWhereTheFailureIsTheGradleSummaryOfFailingTests() {
    String output =
        """
        Execution failed for task ':test'.
        > There were failing tests. See the report
        Caused by: java.io.IOException: broken pipe\
        """;

    assertThat(BuildToolCrash.error(output)).isEmpty();
  }

  @Test
  void namesNoErrorWhereTheOutputHoldsNoToolException() {
    assertThat(BuildToolCrash.in("src/Main.java:3: error: ';' expected\nBUILD FAILED")).isFalse();
  }
}
