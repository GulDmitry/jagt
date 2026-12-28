package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TestsForPathInputTest {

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
