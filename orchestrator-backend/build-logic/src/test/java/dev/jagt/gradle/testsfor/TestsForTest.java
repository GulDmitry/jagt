package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TestsForTest {

  private static final String ROOT_TESTS =
      "orchestrator-backend/src/test/java/dev/jagt/orchestrator/";
  private static final String ADAPTER = "orchestrator-backend/adapter/src/";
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

  @Test
  void printsCompileLintersThenTouchedAndReachingTestsWhenMainClassChanges(
      @TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(ADAPTER + "main/java/a/Foo.java", "class Foo {}")
            .file(ADAPTER + "test/java/a/FooTest.java", "class FooTest {}")
            .file(
                ROOT_TESTS + "PackagesTest.java",
                "class PackagesTest { Path p = Path.of(\"adapter/src/main/java\"); }")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(ADAPTER + "main/java/a/Foo.java"));

    assertThat(plan.lines())
        .containsExactly(
            GRADLE + "600 ./gradlew :adapter:compileJava :adapter:compileTestJava",
            GRADLE
                + "600 ./gradlew :adapter:checkstyleMain :adapter:checkstyleTest"
                + " :adapter:pmdMain :adapter:pmdTest",
            GRADLE + "900 ./gradlew :test --tests '*PackagesTest' :adapter:test -x pitestDiff");
  }

  @Test
  @Tag("scenario:engineering/a-changed-main-class-runs-the-whole-module-suite")
  void runsTheWholeTestSuiteOfTheModuleWhenNoTestNamesTheChangedMainClass(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/core/src/main/java/c/Keeps.java", "record Keeps() {}")
            .file(
                "orchestrator-backend/core/src/test/java/c/TaskStateTest.java",
                "class TaskStateTest {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/core/src/main/java/c/Keeps.java"));

    assertThat(plan.lines()).contains(GRADLE + "900 ./gradlew :core:test -x pitestDiff");
  }

  @Test
  @Tag("scenario:engineering/a-changed-main-class-runs-the-whole-module-suite")
  void runsTheWholeTestSuiteOfEveryModuleWhoseMainClassChanges(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/core/src/main/java/c/Keeps.java", "record Keeps() {}")
            .file("orchestrator-backend/usecase/src/main/java/u/Shelf.java", "class Shelf {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(
            List.of(
                "orchestrator-backend/core/src/main/java/c/Keeps.java",
                "orchestrator-backend/usecase/src/main/java/u/Shelf.java"));

    assertThat(plan.lines())
        .contains(GRADLE + "900 ./gradlew :core:test :usecase:test -x pitestDiff");
  }

  @Test
  void runsNoWholeSuiteWhenOnlyTestClassOfTheModuleChanges(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "orchestrator-backend/core/src/test/java/c/TaskStateTest.java",
                "class TaskStateTest {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/core/src/test/java/c/TaskStateTest.java"));

    assertThat(plan.lines())
        .contains(GRADLE + "900 ./gradlew :core:test --tests '*TaskStateTest' -x pitestDiff");
  }

  @Test
  void analysesTheBoardTestSourceSetWhenItsTestFileChanges(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/src/boardTest/java/b/PageTest.java", "class PageTest {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/src/boardTest/java/b/PageTest.java"));

    assertThat(String.join("\n", plan.lines())).contains(":pmdBoardTest");
  }

  @Test
  @Tag("scenario:test-selection/a-jqwik-class-sits-in-a-module-with-no-property-task")
  void runsJqwikClassOfModuleWithNoPropertyTaskAsPlainTest(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "orchestrator-backend/src/test/java/r/RuleFitnessTest.java",
                "import net.jqwik.api.Property;\nclass RuleFitnessTest {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/src/test/java/r/RuleFitnessTest.java"));

    assertThat(String.join("\n", plan.lines()))
        .contains("test --tests '*RuleFitnessTest'")
        .doesNotContain("propertyTest");
  }

  @Test
  void runsThePropertyTestTaskNamingTheJqwikClassWhenMainClassChanges(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "orchestrator-backend/core/build.gradle",
                "plugins { id 'jagt.property-tests' }")
            .file("orchestrator-backend/core/src/main/java/c/Reducer.java", "class Reducer {}")
            .file(
                "orchestrator-backend/core/src/test/java/c/ReducerProperties.java",
                "import net.jqwik.api.Property;\nclass ReducerProperties {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/core/src/main/java/c/Reducer.java"));

    assertThat(plan.lines())
        .contains(
            GRADLE
                + "900 ./gradlew :core:propertyTest --tests '*ReducerProperties' -x pitestDiff")
        .noneMatch(line -> line.contains(":core:test --tests"));
  }

  @Test
  void runsThePropertyTestTaskWhenTheJqwikClassItselfChanges(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "orchestrator-backend/core/build.gradle",
                "plugins { id 'jagt.property-tests' }")
            .file(
                "orchestrator-backend/core/src/test/java/c/ReducerProperties.java",
                "import net.jqwik.api.Property;\nclass ReducerProperties {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(
            List.of("orchestrator-backend/core/src/test/java/c/ReducerProperties.java"));

    assertThat(plan.lines())
        .contains(
            GRADLE
                + "900 ./gradlew :core:propertyTest --tests '*ReducerProperties' -x pitestDiff")
        .noneMatch(line -> line.contains(":core:test --tests"));
  }

  @Test
  void selectsTestOfDependentModuleThatNamesTheChangedClass(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/core/src/main/java/c/Ticket.java", "class Ticket {}")
            .file(
                "orchestrator-backend/usecase/src/test/java/u/BoardTest.java",
                "class BoardTest { Ticket t; }")
            .file(
                "orchestrator-backend/usecase/build.gradle",
                "dependencies { api project(':core') }")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/core/src/main/java/c/Ticket.java"));

    assertThat(plan.lines())
        .contains(
            GRADLE + "900 ./gradlew :core:test :usecase:test --tests '*BoardTest' -x pitestDiff");
  }

  @Test
  void runsTheDependentsTomcatTestNamingNoClassWhenMainClassChanges(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/surface/src/main/java/s/Doors.java", "class Doors {}")
            .file(ROOT_TESTS + "BoardOnTomcatTest.java", "class BoardOnTomcatTest {}")
            .file(
                "orchestrator-backend/build.gradle",
                "dependencies { implementation project(':surface') }")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/surface/src/main/java/s/Doors.java"));

    assertThat(plan.lines())
        .contains(
            GRADLE
                + "900 ./gradlew :test --tests '*BoardOnTomcatTest' :surface:test -x pitestDiff");
  }

  @Test
  void compilesEverySourceSetWhenMainClassIsRemoved(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/src/e2e/java/e/Flow.java", "class Flow {}")
            .file("orchestrator-backend/stand/src/stand/java/s/Run.java", "class Run {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/surface/src/main/java/s/Gone.java"));

    assertThat(String.join("\n", plan.lines()))
        .contains(":surface:compileJava")
        .contains(":compileE2eJava")
        .contains(":stand:compileStandJava");
  }

  @Test
  void plansOnlyTheSuccessorsTasksWhenSourceSetIsRenamed(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/src/newEval/java/e/CaseTest.java", "class CaseTest {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(
            List.of(
                "orchestrator-backend/src/oldEval/java/e/CaseTest.java",
                "orchestrator-backend/src/newEval/java/e/CaseTest.java"));

    assertThat(plan.lines())
        .startsWith(
            GRADLE + "600 ./gradlew :compileJava :compileTestJava :compileNewEvalJava",
            GRADLE
                + "600 ./gradlew :checkstyleMain :checkstyleTest :pmdMain :pmdTest"
                + " :checkstyleNewEval :pmdNewEval");
  }

  @Test
  @Tag("scenario:test-selection/a-test-reads-a-new-folder")
  void runsOnlyTheTestsWhosePathLiteralNamesFolderHoldingTheChangedFile(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                ROOT_TESTS + "DocLinksTest.java",
                "class DocLinksTest { Path p = Path.of(\"../docs\"); }")
            .file(
                ROOT_TESTS + "SiteTest.java",
                "class SiteTest { Path p = Path.of(\"../site\"); }")
            .file("docs/a.md", "# a")
            .file("site/index.html", "x")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("docs/a.md"));

    assertThat(plan.lines())
        .containsExactly(GRADLE + "900 ./gradlew :test --tests '*DocLinksTest' -x pitestDiff");
  }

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

  @Test
  void runsTheRuleTestScanningTheModuleWhenItsMainSourceChanges(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(ADAPTER + "main/java/a/Foo.java", "class Foo {}")
            .file(
                ROOT_TESTS + "AdapterPorts.java",
                "class AdapterPorts { Path p = Path.of(\"adapter/src/main/java\"); }")
            .file(
                ROOT_TESTS + "SeamSelectionTest.java",
                "class SeamSelectionTest { AdapterPorts a; }")
            .file(ROOT_TESTS + "UnrelatedTest.java", "class UnrelatedTest {}")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(ADAPTER + "main/java/a/Foo.java"));

    assertThat(plan.lines())
        .contains(
            GRADLE
                + "900 ./gradlew :test --tests '*SeamSelectionTest' :adapter:test -x pitestDiff")
        .noneMatch(line -> line.contains("UnrelatedTest"));
  }

  @Test
  void runsNoScanningRuleTestWhenAnotherModuleChanges(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/core/src/main/java/c/Foo.java", "class Foo {}")
            .file(
                ROOT_TESTS + "AdapterPorts.java",
                "class AdapterPorts { Path p = Path.of(\"adapter/src/main/java\"); }")
            .file(
                ROOT_TESTS + "SeamSelectionTest.java",
                "class SeamSelectionTest { AdapterPorts a; }")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/core/src/main/java/c/Foo.java"));

    assertThat(plan.lines()).noneMatch(line -> line.contains("SeamSelectionTest"));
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

  @Test
  void ruleTestAlsoNamingTheChangedWorkflowRunsOnceWhenWorkflowChanges(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                ROOT_TESTS + "CiWorkflowTest.java",
                "class CiWorkflowTest { String f = \"ci.yml\"; }")
            .file(".github/workflows/ci.yml", "on: push")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(".github/workflows/ci.yml"));

    assertThat(plan.lines())
        .containsExactly(GRADLE + "900 ./gradlew :test --tests '*CiWorkflowTest' -x pitestDiff");
  }

  @ParameterizedTest
  @CsvSource({
    "app.server.yml.dist, app.server.yml.dist",
    "specs/master/spec.md, ../specs/master/spec.md"
  })
  void rootTestNamingChangedFileRunsWhenThatFileChanges(
      String changed, String named, @TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                ROOT_TESTS + "StarterTest.java",
                "class StarterTest { String f = \"" + named + "\"; }")
            .file(changed, "a: 1")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(changed));

    assertThat(plan.lines())
        .contains(GRADLE + "900 ./gradlew :test --tests '*StarterTest' -x pitestDiff");
  }

  @Test
  void roleFileRunsTheFitnessTestHoldingTheRoleNameRules(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(ROOT_TESTS + "FitnessTest.java", "class FitnessTest {}")
            .file(
                "orchestrator-backend/src/test/java/technical/m/RoleNamesFitness.java",
                "class RoleNamesFitness { Path p = Path.of(\"../roles\"); }")
            .file("roles/a/role.yml", "id: a")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("roles/a/role.yml"));

    assertThat(plan.lines())
        .containsExactly(GRADLE + "900 ./gradlew :test --tests '*FitnessTest' -x pitestDiff");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"AGENTS.md", ".claude/rules/board.md", "openspec/specs/board/spec.md"})
  void aDocTheDocsEvalReadsRunsTheDocsEval(String doc, @TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "orchestrator-backend/src/roleReadEval/java/e/DocsNavigationEvalTest.java",
                "class DocsNavigationEvalTest { Object a = Path.of(\"../AGENTS.md\");"
                    + " Object b = Path.of(\"../.claude/rules\");"
                    + " Object c = Path.of(\"../openspec/specs\"); }")
            .file(
                "orchestrator-backend/build-logic/src/main/groovy/jagt.evals.gradle",
                """
                tasks.register('docsEval', Test) {
                    testClassesDirs = sourceSets.roleReadEval.output.classesDirs
                    filter { includeTestsMatching '*DocsNavigationEvalTest' }
                }
                """)
            .file(doc, "# a")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(doc));

    assertThat(plan.lines()).contains(GRADLE + "1800 ./gradlew docsEval");
  }

  @Test
  void aDocNoDocsEvalTestReadsRunsNoDocsEval(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "orchestrator-backend/src/roleReadEval/java/e/DocsNavigationEvalTest.java",
                "class DocsNavigationEvalTest { Object a = Path.of(\"../AGENTS.md\");"
                    + " Object b = Path.of(\"../.claude/rules\");"
                    + " Object c = Path.of(\"../openspec/specs\"); }")
            .file(
                "orchestrator-backend/build-logic/src/main/groovy/jagt.evals.gradle",
                """
                tasks.register('docsEval', Test) {
                    testClassesDirs = sourceSets.roleReadEval.output.classesDirs
                    filter { includeTestsMatching '*DocsNavigationEvalTest' }
                }
                """)
            .file("docs/a.md", "# a")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("docs/a.md"));

    assertThat(plan.lines()).noneMatch(line -> line.contains("docsEval"));
  }

  @Test
  void roleBriefChangeRunsThatRolesEvalCases(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("roles/a/brief.md.dist", "## ship")
            .file("roles/a/eval/01-a-ship.yml", "case: a ship")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("roles/a/brief.md.dist"));

    assertThat(plan.lines()).contains(GRADLE + "1800 ./gradlew roleEval -Prole=a");
  }

  @Test
  void roleEvalCaseChangeRunsTheTestsLoadingRoleCases(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                ROOT_TESTS + "eval/ACasesTest.java",
                "class ACasesTest { Path p = Path.of(\"../roles/a/eval\"); }")
            .file(ROOT_TESTS + "eval/AReaderTest.java", "class AReaderTest {}")
            .file("roles/a/eval/02-a-plan.yml", "case: a plan")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("roles/a/eval/02-a-plan.yml"));

    assertThat(plan.lines())
        .contains(GRADLE + "900 ./gradlew :test --tests '*ACasesTest' -x pitestDiff")
        .noneMatch(line -> line.contains("AReaderTest"));
  }

  @Test
  void configChangeRunsEvalCasesOfOnlyTheRolesNamingModelKey(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "app.yml.dist",
                "  roles:\n"
                    + "    a:\n"
                    + "      # model: big\n"
                    + "    b:\n"
                    + "      enabled: false\n")
            .file("roles/a/eval/01-a.yml", "case: a")
            .file("roles/b/eval/01-b.yml", "case: b")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("app.yml.dist"));

    assertThat(plan.lines())
        .contains(GRADLE + "1800 ./gradlew roleEval -Prole=a")
        .doesNotContain(GRADLE + "1800 ./gradlew roleEval -Prole=b");
  }

  @Test
  void configChangeRunsNoEvalCasesWhenModelKeyBelongsToNoRole(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "app.yml.dist",
                "  assistant:\n    model: haiku\n  roles:\n    a:\n      mode: x\n")
            .file("roles/a/eval/01-a.yml", "case: a")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("app.yml.dist"));

    assertThat(plan.lines()).noneMatch(line -> line.contains("roleEval"));
  }

  @Test
  void buildLogicChangeRunsTheBuildLogicTests(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/build-logic/src/main/java/a/B.java", "class B {}")
            .file("orchestrator-backend/build-logic/build.gradle", "gradlePlugin {}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/build-logic/src/main/java/a/B.java"));

    assertThat(plan.lines())
        .containsExactly(
            GRADLE + "2700 ./gradlew test --rerun-tasks",
            "cd orchestrator-backend/build-logic && timeout 600 ../gradlew test");
  }

  @Test
  void buildFileChangeRunsTheWholeSuiteInPlaceOfTheTouchedTests(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo).file("orchestrator-backend/build.gradle", "x").settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("orchestrator-backend/build.gradle"));

    assertThat(plan.lines())
        .contains(GRADLE + "2700 ./gradlew test --rerun-tasks")
        .noneMatch(line -> line.contains("--tests"));
  }

  @Test
  void changeUnderFolderWithPackageJsonRunsItsNpmScripts(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("board/app.js", "x")
            .file("board/package.json", "{}")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("board/app.js"));

    assertThat(plan.lines()).contains("cd board && timeout 600 sh -c 'npm run lint && npm test'");
  }

  @Test
  @Tag("scenario:test-selection/a-test-reads-a-new-folder")
  void namesTheSourceSetSuiteThatReadsTheChangedFolderForTheBatchGate(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                "orchestrator-backend/src/boardTest/java/b/PageTest.java",
                "class PageTest { Path p = Path.of(\"../board\"); }")
            .file("board/app.css", "x")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("board/app.css"));

    assertThat(plan.batch()).containsExactly("root:boardTest");
    assertThat(plan.unreached()).isEmpty();
  }

  @Test
  void failsNamingTheCommandWhenTheBaseBranchIsMissing(@TempDir Path repo) throws Exception {
    TestsFor testsFor = TestRepoBuilder.in(repo).file("board/app.js", "x").settings()
            .tracked();

    assertThatThrownBy(() -> testsFor.changedAgainst("release"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("git failed, exit")
        .hasMessageContaining("release...HEAD");
  }

  @Test
  void locatesRootSourcesWhenTheTaskDirectoryIsTheRepositoryTop(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("src/main/java/a/Foo.java", "class Foo {}")
            .file("src/test/java/a/FooTest.java", "class FooTest {}")
            .trackedAtTheTop();

    TestsFor.Plan plan = testsFor.plan(List.of("src/main/java/a/Foo.java"));

    assertThat(plan.lines())
        .contains("cd . && timeout 900 ./gradlew :test --tests '*FooTest' -x pitestDiff");
  }

  @Test
  void pathsGivenWithTheRepositoryRootAreStrippedToRelativeOnes(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor = TestRepoBuilder.in(repo).file("board/app.js", "x").settings()
            .tracked();

    String stripped = testsFor.stripRoot(repo.toRealPath() + "/board/app.js");

    assertThat(stripped).isEqualTo("board/app.js");
  }

  @Test
  void failsNamingThePathWhenAnEntryNamesNoFileAndNoDeletion(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/src/main/java/a/Foo.java", "x")
            .settings()
            .committed();

    assertThatThrownBy(
            () ->
                testsFor.resolve(
                    List.of("../orchestrator-backend/src/main/java/a/Gone.java"), "HEAD"))
        .isInstanceOf(UnknownPathException.class)
        .hasMessageContaining("orchestrator-backend/src/main/java/a/Gone.java");
  }

  @Test
  void resolvesDotDotEntriesAgainstTheBackendWhenTheFileExists(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/src/main/java/a/Foo.java", "x")
            .settings()
            .committed();

    List<String> resolved =
        testsFor.resolve(List.of("../orchestrator-backend/src/main/java/a/Foo.java"), "HEAD");

    assertThat(resolved).containsExactly("orchestrator-backend/src/main/java/a/Foo.java");
  }
}

