package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TestsForRuleTestReachTest {

  private static final String ROOT_TESTS =
      "orchestrator-backend/src/test/java/dev/jagt/orchestrator/";
  private static final String ADAPTER = "orchestrator-backend/adapter/src/";
  private static final String GRADLE = "cd orchestrator-backend && timeout ";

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
}
