package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestsForBuildChangesTest {

  private static final String GRADLE = "cd orchestrator-backend && timeout ";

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
}
