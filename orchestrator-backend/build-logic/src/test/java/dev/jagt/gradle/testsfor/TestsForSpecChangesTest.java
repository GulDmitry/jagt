package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TestsForSpecChangesTest {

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

  @Test
  @Tag("scenario:spec-changes/a-change-touches-a-scenario")
  void runsEveryTestNamingScenarioOfChangeDelta(@TempDir Path repo) throws Exception {
    String delta = "openspec/changes/abc-42/specs/board/spec.md";
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(FITNESS_YML, FITNESS_YML_TEXT)
            .file(delta, "#### Scenario: A card grows\n- **WHEN** x\n#### Scenario: Other one\n")
            .file(
                "orchestrator-backend/usecase/src/test/java/u/CardTest.java",
                "@Tag(\"scenario:board/a-card-grows\")\nclass CardTest {}")
            .file(
                "orchestrator-backend/usecase/src/test/java/u/MarginTest.java",
                "@Tag(\"scenario:board/a-card-grows-more\")\nclass MarginTest {}")
            .file("scripts/guards/test/card.bats", "# scenario: board/other-one\n")
            .file("board/test/card.test.js", "// scenario: board/a-card-grows\n")
            .file("board/package.json", "{}")
            .file("roles/judge/eval/01.yml", "# scenario: board/a-card-grows\ncase: x\n")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(delta));

    assertThat(String.join("\n", plan.lines()))
        .contains(
            ":usecase:test --tests '*CardTest'", "timeout 600 bats scripts/guards/test/card.bats")
        .contains(
            "roleEval -Prole=judge", "cd board && timeout 600 sh -c 'npm run lint && npm test'")
        .doesNotContain("MarginTest");
  }

  @Test
  void runsNoScenarioTestForChangeThatTouchesNoDelta(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(FITNESS_YML, FITNESS_YML_TEXT)
            .file("openspec/specs/board/spec.md", "#### Scenario: A card grows\n")
            .file(
                "orchestrator-backend/usecase/src/test/java/u/CardTest.java",
                "@Tag(\"scenario:board/a-card-grows\")\nclass CardTest {}")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("openspec/specs/board/spec.md"));

    assertThat(String.join("\n", plan.lines())).doesNotContain("CardTest");
  }

  @Test
  void runsEveryRootTestReadingTheSpecsWhenOneSpecChanges(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(FITNESS_YML, FITNESS_YML_TEXT)
            .file(
                ROOT_TESTS + "SpecLimitsTest.java",
                "class SpecLimitsTest { Object a = DocFiles.specs(); }")
            .file(
                ROOT_TESTS + "SpecIndexTest.java",
                "class SpecIndexTest { Object a = Path.of(\"../openspec/specs\"); }")
            .file(
                ROOT_TESTS + "SpecSymbolsTest.java",
                "class SpecSymbolsTest { Object a = DocFiles.specs(); }")
            .file(
                ROOT_TESTS + "DocFiles.java",
                "class DocFiles { Path p = Path.of(\"../openspec/specs\"); }")
            .file(ROOT_TESTS + "PackagesTest.java", "class PackagesTest {}")
            .file("openspec/specs/board/spec.md", "# a")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("openspec/specs/board/spec.md"));

    assertThat(String.join("\n", plan.lines()))
        .contains("*SpecIndexTest", "*SpecSymbolsTest", "*SpecLimitsTest")
        .doesNotContain("PackagesTest");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "openspec/specs/board/spec.md",
        "openspec/changes/abc-42/proposal.md",
        "openspec/config.yaml"
      })
  void namesTheSpecValidationForEveryFileUnderOpenspec(String path, @TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(FITNESS_YML, FITNESS_YML_TEXT)
            .file(
                ROOT_TESTS + "SpecsValidTest.java",
                "class SpecsValidTest { String c = \"openspec\"; }")
            .file(ROOT_TESTS + "PackagesTest.java", "class PackagesTest {}")
            .file(path, "x")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(path));

    assertThat(String.join("\n", plan.lines()))
        .contains("*SpecsValidTest")
        .doesNotContain("PackagesTest");
  }
}
