package dev.jagt.gradle.pitest;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class PitestDiffSurvivorsTargetTestsTest {

  @Test
  @Tag("scenario:test-gates/a-changed-class-is-tested-through-another-class-s-test")
  void everyTargetTestsAssignmentIsAllJagtTestsSoCoverageAnalysisPicksEachMutantsTests()
      throws IOException {
    String script = Files.readString(Path.of("src/main/groovy/jagt.pitest.gradle"));

    List<String> assigned =
        Pattern.compile("targetTests\\s*=\\s*(.+)")
            .matcher(script)
            .results()
            .map(MatchResult::group)
            .map(line -> line.replaceFirst("^.*targetTests\\s*=\\s*", "").strip())
            .toList();

    assertThat(assigned).isNotEmpty().containsOnly("['dev.jagt.*']");
  }

  @Test
  @Tag("scenario:test-gates/a-changed-class-is-tested-through-another-class-s-test")
  void everyExcludedTestClassesAssignmentSkipsPropertyClassesSoNoPropertyRunsAgainstOneMutant()
      throws IOException {
    String script = Files.readString(Path.of("src/main/groovy/jagt.pitest.gradle"));

    List<String> assigned =
        Pattern.compile("excludedTestClasses\\s*=\\s*(.+)")
            .matcher(script)
            .results()
            .map(MatchResult::group)
            .map(line -> line.replaceFirst("^.*excludedTestClasses\\s*=\\s*", "").strip())
            .toList();

    assertThat(assigned)
        .isNotEmpty()
        .containsOnly("['dev.jagt.*Properties', 'dev.jagt.orchestrator.FitnessTest']");
  }
}
