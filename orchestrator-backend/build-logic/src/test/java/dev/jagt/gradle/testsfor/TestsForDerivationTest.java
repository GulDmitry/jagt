package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestsForDerivationTest {

  private static final String ROOT_TESTS =
      "orchestrator-backend/src/test/java/dev/jagt/orchestrator/";
  private static final String GRADLE = "cd orchestrator-backend && timeout ";

  @Test
  @Tag("scenario:test-selection/a-path-reaches-no-suite")
  void namesPathNoTestNorRowNorBuildReads(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                ROOT_TESTS + "DocLinksTest.java", "class DocLinksTest { String d = \"../docs\"; }")
            .file("docs/a.md", "# a")
            .file("misc/orphan.txt", "x")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("docs/a.md", "misc/orphan.txt"));

    assertThat(plan.unreached()).containsExactly("misc/orphan.txt");
  }

  @Test
  @Tag("scenario:test-selection/a-path-reaches-no-suite")
  void runsTheWholeSuiteForPathOnlyBuildFileNames(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(".tool-versions", "java 25")
            .file(
                "orchestrator-backend/build-logic/build.gradle",
                "def v = file('../../.tool-versions')")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(".tool-versions"));

    assertThat(plan.lines()).containsExactly(GRADLE + "2700 ./gradlew test --rerun-tasks");
    assertThat(plan.unreached()).isEmpty();
  }

  @Test
  @Tag("scenario:test-selection/a-path-reaches-no-suite")
  void runsShellTestFileItself(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo).file("scripts/guards/test/a.bats", "x").settings().tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("scripts/guards/test/a.bats"));

    assertThat(plan.lines()).containsExactly("timeout 600 bats scripts/guards/test/a.bats");
  }

  @Test
  @Tag("scenario:test-selection/a-source-set-or-a-module-appears")
  void runsTheWholeModuleSuiteWhenTestResourceOfTheModuleChanges(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/core/src/test/resources/trails/a.jsonl", "{}")
            .settings()
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/core/src/test/resources/trails/a.jsonl"));

    assertThat(plan.lines()).containsExactly(GRADLE + "900 ./gradlew :core:test -x pitestDiff");
  }

  @Test
  @Tag("scenario:test-selection/a-source-set-or-a-module-appears")
  void readsModuleAddedToSettingsWithNoEditOfTheSelection(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/settings.gradle", "include 'ledger'\n")
            .file("orchestrator-backend/ledger/src/main/java/l/Book.java", "class Book {}")
            .tracked();

    TestsFor.Plan plan =
        testsFor.plan(List.of("orchestrator-backend/ledger/src/main/java/l/Book.java"));

    assertThat(plan.lines())
        .contains(
            GRADLE + "600 ./gradlew :ledger:compileJava :ledger:compileTestJava",
            GRADLE + "900 ./gradlew :ledger:test -x pitestDiff");
  }

  @Test
  @Tag("scenario:test-selection/a-test-reads-a-new-folder")
  void runsTheTestListingTrackedFilesWhoseRegexLiteralMatchesTheChangedFile(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(
                ROOT_TESTS + "PinningTest.java",
                """
                class PinningTest {
                  String files = "git ls-files";
                  String name = "(Dockerfile.*|.*\\\\.Dockerfile)";
                }
                """)
            .file("base/Dockerfile.ci", "FROM a")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("base/Dockerfile.ci"));

    assertThat(plan.lines())
        .containsExactly(GRADLE + "900 ./gradlew :test --tests '*PinningTest' -x pitestDiff");
  }

  @Test
  @Tag("scenario:test-selection/a-test-imports-a-changed-main-class")
  void runsTheSuiteThatReachesChangedTestHelperThroughAnotherHelper(@TempDir Path repo)
      throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(ROOT_TESTS + "CyclesTest.java", "class CyclesTest { ClassCyclesFitness f; }")
            .file(ROOT_TESTS + "ClassCyclesFitness.java", "class ClassCyclesFitness { Graph g; }")
            .file(ROOT_TESTS + "Graph.java", "class Graph {}")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(ROOT_TESTS + "Graph.java"));

    assertThat(plan.lines()).anyMatch(line -> line.contains("--tests '*CyclesTest'"));
  }

  @Test
  @Tag("scenario:test-selection/the-host-has-only-gtimeout")
  void prefixesEveryLineKindWithTheResolvedBinary(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("scripts/guards/test/a.bats", "x")
            .file("orchestrator-backend/stand/gradle.lockfile", "x")
            .settings()
            .trackedWith(new Timeout("gtimeout"));

    TestsFor.Plan plan =
        testsFor.plan(
            List.of("scripts/guards/test/a.bats", "orchestrator-backend/stand/gradle.lockfile"));

    assertThat(plan.lines())
        .contains(
            "gtimeout 600 bats scripts/guards/test/a.bats",
            "cd orchestrator-backend && gtimeout 600 ./gradlew "
                + ":stand:compileJava :stand:compileTestJava");
  }

  @Test
  @Tag("scenario:test-selection/the-host-has-neither-binary")
  void printsLinesWithNoPrefixWhenNoBinaryResolves(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("scripts/guards/test/a.bats", "x")
            .settings()
            .trackedWith(new Timeout(""));

    TestsFor.Plan plan = testsFor.plan(List.of("scripts/guards/test/a.bats"));

    assertThat(plan.lines()).containsExactly("bats scripts/guards/test/a.bats");
  }

  @Test
  @Tag("scenario:test-selection/a-change-to-a-class-under-flow-or-to-a-board-asset")
  void listsEveryBoardSuiteWhenOneBoardAssetChanges(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("board/ui/settings-rows.js", "export const row = 1;")
            .file(
                "orchestrator-backend/src/boardTest/java/b/AlphaBoardTest.java",
                "class AlphaBoardTest {}")
            .file(
                "orchestrator-backend/src/boardTest/java/b/BetaBoardTest.java",
                "class BetaBoardTest {}")
            .file(
                "orchestrator-backend/build-logic/src/main/groovy/suites.gradle",
                "tasks.register('boardTest', Test) {\n"
                    + "    ext.testsForByName = true\n"
                    + "    ext.testsForCrossing = ['../board/': 'Test']\n"
                    + "    testClassesDirs = sourceSets.boardTest.output.classesDirs\n"
                    + "}\n")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("board/ui/settings-rows.js"));

    assertThat(plan.lines())
        .contains(
            GRADLE
                + "900 ./gradlew :boardTest --tests '*AlphaBoardTest' --tests '*BetaBoardTest'");
  }

  @Test
  @Tag("scenario:test-selection/a-change-to-a-class-under-flow-or-to-a-board-asset")
  void listsEveryBoardSuiteWhenOneClassUnderTheChartChanges(@TempDir Path repo) throws Exception {
    String status = "orchestrator-backend/core/src/main/java/c/flow/Status.java";
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(status, "final class Status {}")
            .file(
                "orchestrator-backend/build.gradle",
                "dependencies { implementation project(':core') }")
            .file(
                "orchestrator-backend/src/boardTest/java/b/AlphaBoardTest.java",
                "class AlphaBoardTest {}")
            .file(
                "orchestrator-backend/build-logic/src/main/groovy/suites.gradle",
                "tasks.register('boardTest', Test) {\n"
                    + "    ext.testsForByName = true\n"
                    + "    ext.testsForCrossing = ['core/src/main/java/c/flow/': 'Test']\n"
                    + "    testClassesDirs = sourceSets.boardTest.output.classesDirs\n"
                    + "}\n")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(status));

    assertThat(plan.lines())
        .contains(GRADLE + "900 ./gradlew :boardTest --tests '*AlphaBoardTest'");
  }

  @Test
  @Tag("scenario:test-selection/a-source-set-or-a-module-appears")
  void compilesAndTestsTheModuleWhenItsLockfileChanges(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file("orchestrator-backend/stand/gradle.lockfile", "x")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of("orchestrator-backend/stand/gradle.lockfile"));

    assertThat(plan.lines())
        .contains(
            GRADLE + "600 ./gradlew :stand:compileJava :stand:compileTestJava",
            GRADLE + "900 ./gradlew :stand:test -x pitestDiff");
  }
}
