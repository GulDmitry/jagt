package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestsForCrossingTest {

  private static final String GRADLE = "cd orchestrator-backend && timeout ";
  private static final String SUITES =
      "orchestrator-backend/build-logic/src/main/groovy/suites.gradle";
  private static final String ROOT_BUILD = "orchestrator-backend/build.gradle";
  private static final String E2E = "orchestrator-backend/src/e2e/java/e/";
  private static final String TASK_BLOCK =
      "tasks.register('e2eTest', Test) {\n"
          + "    ext.testsForByName = true\n"
          + "    ext.testsForCrossing = ['core/src/main/java/c/flow/': 'FlowTest']\n"
          + "    testClassesDirs = sourceSets.e2e.output.classesDirs\n"
          + "}\n";

  @Test
  @Tag("scenario:test-selection/a-change-under-a-path-every-flow-crosses")
  void listsEveryFlowWhenOneClassUnderTheCrossedPathChanges(@TempDir Path repo) throws Exception {
    String offers = "orchestrator-backend/core/src/main/java/c/flow/TaskOffers.java";
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(offers, "final class TaskOffers {}")
            .file(ROOT_BUILD, "dependencies { implementation project(':core') }")
            .file(E2E + "JudgeFlowTest.java", "class JudgeFlowTest { Clock clock; }")
            .file(E2E + "DeployFlowTest.java", "class DeployFlowTest { Clock clock; }")
            .file(E2E + "TmuxHostE2eTest.java", "class TmuxHostE2eTest { Clock clock; }")
            .file(SUITES, TASK_BLOCK)
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(offers));

    assertThat(plan.lines())
        .contains(
            GRADLE
                + "900 ./gradlew :e2eTest --tests '*DeployFlowTest'"
                + " --tests '*JudgeFlowTest'");
  }

  @Test
  @Tag("scenario:test-selection/a-change-under-a-path-every-flow-crosses")
  void listsNoFlowWhenTheChangedClassLiesOutsideTheCrossedPath(@TempDir Path repo)
      throws Exception {
    String clock = "orchestrator-backend/core/src/main/java/c/time/Ticks.java";
    TestsFor testsFor =
        TestRepoBuilder.in(repo)
            .file(clock, "final class Ticks {}")
            .file(ROOT_BUILD, "dependencies { implementation project(':core') }")
            .file(E2E + "JudgeFlowTest.java", "class JudgeFlowTest { Clock clock; }")
            .file(SUITES, TASK_BLOCK)
            .settings()
            .tracked();

    TestsFor.Plan plan = testsFor.plan(List.of(clock));

    assertThat(String.join("\n", plan.lines())).doesNotContain("e2eTest");
  }
}
