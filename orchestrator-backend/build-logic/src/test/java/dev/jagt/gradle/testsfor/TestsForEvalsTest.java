package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TestsForEvalsTest {

  private static final String ROOT_TESTS =
      "orchestrator-backend/src/test/java/dev/jagt/orchestrator/";
  private static final String GRADLE = "cd orchestrator-backend && timeout ";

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
}
