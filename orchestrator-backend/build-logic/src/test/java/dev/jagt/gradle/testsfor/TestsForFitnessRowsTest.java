package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TestsForFitnessRowsTest {

  private static final String ROOT_TESTS =
      "orchestrator-backend/src/test/java/dev/jagt/orchestrator/";
  private static final String FITNESS_YML = "fitness.yml";
  private static final String FITNESS_YML_TEXT =
      """
      technical:
        maintainability:
          analysability:
            page-lines: { engine: scan, glob: "../AGENTS.md,../openspec/specs/*/spec.md", governs: size, max: 200 }
            rule-lines: { engine: scan, glob: "../docs/rules/*.md", governs: size, max: 100 }
            decision-lines: { engine: scan, glob: "../docs/decisions/????-*.md", governs: size, max: 50 }
        security:
          integrity:
            other-lines: { engine: scan, glob: "../notes/*.md", governs: size, max: 5 }
      """;
  private static final String GRADLE = "cd orchestrator-backend && timeout ";

  @ParameterizedTest
  @ValueSource(
      strings = {
        "openspec/specs/board/spec.md",
        "docs/rules/ci.md",
        "docs/decisions/0001-a.md",
        "AGENTS.md"
      })
  void runsTheMaintainabilitySizeRowsWhenBudgetedMarkdownChanges(String changed, @TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(FITNESS_YML, FITNESS_YML_TEXT)
            .file(changed, "# a")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(changed));

    assertThat(plan.lines())
        .contains(
            GRADLE + "900 ./gradlew :test --tests '*FitnessTest' -x pitestDiff",
            GRADLE
                + "600 ./gradlew fitness -Pfitness.block=technical.maintainability.analysability");
  }

  @Test
  void runsOnlyTheFitnessBlockOfTheRowWhoseGlobCoversTheChangedFile(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                FITNESS_YML,
                """
                technical:
                  security:
                    ci-rule: { engine: scan, glob: "../.github/workflows/ci.yml", regex: "x", governs: count, max: 0 }
                    doc-rule: { engine: scan, glob: "../docs/*.md", regex: "x", governs: count, max: 0 }
                  maintainability:
                    modularity:
                      script-rule: { engine: scan, glob: "../scripts/*.sh", regex: "x", governs: count, max: 0 }
                """)
            .file(".github/workflows/ci.yml", "x")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(".github/workflows/ci.yml"));

    assertThat(plan.lines())
        .contains(GRADLE + "600 ./gradlew fitness -Pfitness.block=technical.security")
        .noneMatch(line -> line.contains("technical.maintainability"));
  }

  @Test
  void runsOneFitnessLinePerBlockWhenRowsOfTwoBlocksCoverTheChangedFile(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                FITNESS_YML,
                """
                technical:
                  maintainability:
                    modularity:
                      a-rule: { engine: scan, glob: "../a/*.md", regex: "x", governs: count, max: 0 }
                  security:
                    integrity:
                      b-rule: { engine: scan, glob: "../a/*.md", regex: "x", governs: count, max: 0 }
                """)
            .file("a/x.md", "x")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("a/x.md"));

    assertThat(plan.lines())
        .contains(
            GRADLE + "600 ./gradlew fitness -Pfitness.block=technical.maintainability.modularity",
            GRADLE + "600 ./gradlew fitness -Pfitness.block=technical.security.integrity");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "notes/a.md",
        "docs/decisions/001-a.md",
        "docs/decisions/00001-a.md",
        "docs/x/y.md"
      })
  void runsNoSizeRowsWhenMarkdownIsOutsideEverySizeRow(String changed, @TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo).file(FITNESS_YML, FITNESS_YML_TEXT).file(changed, "# a").settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(changed));

    assertThat(plan.lines()).noneMatch(line -> line.contains("technical.maintainability"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"docs/decisions/0001-a.md", ".github/workflows/ci.yml"})
  void runsTheFitnessTestWhenFileInScanRowGlobChanges(String changed, @TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                FITNESS_YML,
                """
                technical:
                  security:
                    ci-rule: { engine: scan, glob: "../.github/workflows/ci.yml,../docs/decisions/*.md", regex: "x", governs: count, max: 0 }
                    brace-rule: { engine: scan, glob: "**/*.{gradle,yml}", regex: "x", governs: count, max: 0 }
                """)
            .file(ROOT_TESTS + "FitnessTest.java", "class FitnessTest {}")
            .file(changed, "x")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(changed));

    assertThat(plan.lines())
        .contains(GRADLE + "900 ./gradlew :test --tests '*FitnessTest' -x pitestDiff");
  }

  @Test
  void runsNoFitnessTestWhenFileMatchesNoScanRowGlob(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                FITNESS_YML,
                """
                technical:
                  security:
                    ci-rule: { engine: scan, glob: "../.github/workflows/ci.yml", regex: "x", governs: count, max: 0 }
                """)
            .file(ROOT_TESTS + "FitnessTest.java", "class FitnessTest {}")
            .file(".github/workflows/other.yml", "x")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(".github/workflows/other.yml"));

    assertThat(plan.lines()).noneMatch(line -> line.contains("FitnessTest"));
  }
}
