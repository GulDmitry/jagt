package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestsForTest {

  private static final String ROOT_TESTS =
      "orchestrator-backend/src/test/java/dev/jagt/orchestrator/";
  private static final String ADAPTER = "orchestrator-backend/adapter/src/";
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
}
