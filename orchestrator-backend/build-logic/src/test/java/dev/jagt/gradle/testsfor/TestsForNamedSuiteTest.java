package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestsForNamedSuiteTest {

  private static final String GRADLE = "cd orchestrator-backend && timeout ";
  private static final String SUITES =
      "orchestrator-backend/build-logic/src/main/groovy/suites.gradle";
  private static final String CODE_HOST = "orchestrator-backend/core/src/main/java/c/CodeHost.java";
  private static final String E2E = "orchestrator-backend/src/e2e/java/e/";

  @Test
  @Tag("scenario:test-selection/a-flow-names-a-changed-main-class")
  void listsEachE2eFlowNamingTheChangedMainClassAndNoOther(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(CODE_HOST, "interface CodeHost {}")
            .file(E2E + "ConflictFlowTest.java", "class ConflictFlowTest { CodeHost host; }")
            .file(E2E + "StalledFlowTest.java", "class StalledFlowTest { CodeHost host; }")
            .file(E2E + "LifecycleFlowTest.java", "class LifecycleFlowTest { Clock clock; }")
            .file(
                SUITES,
                "tasks.register('e2eTest', Test) {\n"
                    + "    ext.testsForByName = true\n"
                    + "    testClassesDirs = sourceSets.e2e.output.classesDirs\n"
                    + "}\n")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(CODE_HOST));

    assertThat(plan.lines())
        .contains(
            GRADLE
                + "900 ./gradlew :e2eTest --tests '*ConflictFlowTest'"
                + " --tests '*StalledFlowTest'");
    assertThat(plan.batch()).isEmpty();
  }

  @Test
  @Tag("scenario:test-selection/a-flow-names-a-changed-main-class")
  void namesTheSetForTheBatchGateWhenItsTaskIsNotRunByName(@TempDir Path repo) throws Exception {
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(CODE_HOST, "interface CodeHost {}")
            .file(E2E + "ConflictFlowTest.java", "class ConflictFlowTest { CodeHost host; }")
            .file(
                SUITES,
                "tasks.register('e2eTest', Test) {\n"
                    + "    testClassesDirs = sourceSets.e2e.output.classesDirs\n"
                    + "}\n")
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(CODE_HOST));

    assertThat(plan.batch()).containsExactly("root:e2e");
    assertThat(String.join("\n", plan.lines())).doesNotContain("e2eTest");
  }
}
