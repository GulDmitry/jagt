package dev.jagt.gradle.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.gradle.api.GradleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DependencySetTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "orchestrator-backend/adapter/gradle.lockfile",
        "orchestrator-backend/build-logic/buildscript-gradle.lockfile",
        "orchestrator-backend/settings-gradle.lockfile",
        "orchestrator-backend/gradle/libs.versions.toml",
        "orchestrator-backend/gradle/verification-metadata.xml",
        "board/package-lock.json"
      })
  void scansWhenTheDependencySetChanged(String path) {
    assertThat(DependencySet.scanNeeded("origin/main", _ -> List.of("README.md", path)))
        .isTrue();
  }

  @Test
  void scansNothingWhenOnlyCodeAndDocsChanged() {
    assertThat(
            DependencySet.scanNeeded(
                "origin/main",
                _ -> List.of("orchestrator-backend/core/src/main/java/A.java", "docs/a.md")))
        .isFalse();
  }

  @ParameterizedTest
  @ValueSource(strings = {"all", " "})
  void scansAlwaysWhenTheBaseIsAllOrBlank(String base) {
    assertThat(DependencySet.scanNeeded(base, _ -> List.of())).isTrue();
  }

  @Test
  void scansAlwaysWhenThereIsNoBase() {
    assertThat(DependencySet.scanNeeded(null, _ -> List.of())).isTrue();
  }

  @Test
  void scansWhenTheBaseCannotBeDiffed() {
    assertThat(
            DependencySet.scanNeeded(
                "origin/main",
                _ -> {
                  throw new GradleException("git diff failed");
                }))
        .isTrue();
  }
}
