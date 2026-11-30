package dev.jagt.gradle.testsfor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CiJobsTest {

  private final CiJobs ciJobs = new CiJobs(new Layout("orchestrator-backend"));

  @ParameterizedTest
  @ValueSource(
      strings = {
        "orchestrator-backend/adapter/src/test/java/a/FooTest.java",
        "orchestrator-backend/core/src/main/resources/application.yml",
        "orchestrator-backend/src/test/resources/fixture.json",
        "orchestrator-backend/surface/src/test/java/s/BarTest.java"
      })
  void runsOnlyTestWhenOnlyTestSourcesOrResourcesChange(String path) {
    assertThat(ciJobs.jobsFor(List.of(path))).containsExactly("test");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "orchestrator-backend/adapter/src/main/java/a/Foo.java",
        "orchestrator-backend/src/main/java/dev/Main.java"
      })
  void addsHeavyWhenAppMainJavaChanges(String path) {
    assertThat(ciJobs.jobsFor(List.of(path))).containsExactly("test", "heavy");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "install.sh",
        "install.ps1",
        "Dockerfile",
        "base/Dockerfile.ci",
        "entrypoint.sh",
        "orchestrator-backend/src/installTest/java/i/InstallRunTest.java"
      })
  void addsBothInstallJobsWhenAnInstallScriptOrImagePathChanges(String path) {
    assertThat(ciJobs.jobsFor(List.of(path))).containsExactly("test", "install", "install-macos");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "orchestrator-backend/build.gradle",
        "orchestrator-backend/gradle/verification-metadata.xml",
        "orchestrator-backend/build-logic/src/main/groovy/jagt.suites.gradle",
        "orchestrator-backend/core/gradle.lockfile",
        "board/package-lock.json",
        ".github/workflows/ci.yml"
      })
  void addsAuditAndCodeQlWhenBuildOrDependencyOrWorkflowFileChanges(String path) {
    assertThat(ciJobs.jobsFor(List.of(path))).containsExactly("test", "audit", "codeql");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "board/app.js",
        "board/components/card.js",
        "board/index.html",
        ".github/codeql/codeql-config.yml"
      })
  void addsCodeQlAloneWhenScannedBoardScriptOrCodeQlConfigChanges(String path) {
    assertThat(ciJobs.jobsFor(List.of(path))).containsExactly("test", "codeql");
  }

  @ParameterizedTest
  @ValueSource(strings = {"board/vendor/lib.js", "board/app.css"})
  void leavesCodeQlOutWhenBoardFileIsVendoredOrNotScript(String path) {
    assertThat(ciJobs.jobsFor(List.of(path))).containsExactly("test");
  }

  @Test
  void listsJobsInCiLocalOrderWithoutStandWhenEverythingChanges() {
    List<String> jobs =
        ciJobs.jobsFor(
            List.of(
                ".github/workflows/ci.yml",
                "install.sh",
                "orchestrator-backend/adapter/src/main/java/a/Foo.java"));

    assertThat(jobs)
        .containsExactly("test", "heavy", "install", "install-macos", "audit", "codeql");
  }

  @Test
  void selectsNothingWhenNothingChanged() {
    assertThat(ciJobs.jobsFor(List.of())).isEmpty();
  }
}
