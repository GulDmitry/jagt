package dev.jagt.gradle.propertytests;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PropertyTestsTest {

  private static final String BUILD =
      """
      plugins {
        id 'java'
        id 'jagt.property-tests'
      }
      """;

  @Test
  void runsThePropertiesAfterAnUnfilteredTestRun(@TempDir Path project) throws Exception {
    Files.writeString(project.resolve("settings.gradle"), "");
    Files.writeString(project.resolve("build.gradle"), BUILD);

    String plan =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments("test", "--dry-run", "--no-configuration-cache")
            .build()
            .getOutput();

    assertThat(plan).contains(":test SKIPPED", ":propertyTest SKIPPED");
  }

  @Test
  void leavesThePropertyTaskOutWhenTheTestRunIsFilteredToOneClass(@TempDir Path project)
      throws Exception {
    Files.writeString(project.resolve("settings.gradle"), "");
    Files.writeString(project.resolve("build.gradle"), BUILD);

    String plan =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments(
                "test", "--tests", "*SomeTest", "--dry-run", "--no-configuration-cache")
            .build()
            .getOutput();

    assertThat(plan).contains(":test SKIPPED").doesNotContain("propertyTest");
  }

  @Test
  void keepsThePropertyTaskInCheck(@TempDir Path project) throws Exception {
    Files.writeString(project.resolve("settings.gradle"), "");
    Files.writeString(project.resolve("build.gradle"), BUILD);

    String plan =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments("check", "--dry-run", "--no-configuration-cache")
            .build()
            .getOutput();

    assertThat(plan).contains(":propertyTest SKIPPED");
  }

  @Test
  void runsOnlyThePropertyTaskWhenItIsFilteredItself(@TempDir Path project) throws Exception {
    Files.writeString(project.resolve("settings.gradle"), "");
    Files.writeString(project.resolve("build.gradle"), BUILD);

    String plan =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments(
                "propertyTest",
                "--tests",
                "*SomeProperties",
                "--dry-run",
                "--no-configuration-cache")
            .build()
            .getOutput();

    assertThat(plan).contains(":propertyTest SKIPPED").doesNotContain(":test SKIPPED");
  }

  @Test
  void skipsThePropertyTaskWhenTheRunIsQuick(@TempDir Path project) throws Exception {
    Files.writeString(project.resolve("settings.gradle"), "");
    Files.writeString(project.resolve("build.gradle"), BUILD);

    BuildResult result =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments("propertyTest", "-Pquick", "--no-configuration-cache")
            .build();

    assertThat(result.task(":propertyTest").getOutcome())
        .as(result.getOutput())
        .isEqualTo(TaskOutcome.SKIPPED);
  }

  @Test
  void runsThePropertyTaskWhenTheRunIsNotQuick(@TempDir Path project) throws Exception {
    Files.writeString(project.resolve("settings.gradle"), "");
    Files.writeString(project.resolve("build.gradle"), BUILD);

    Map<String, String> environment = new HashMap<>(System.getenv());
    environment.remove("ORG_GRADLE_PROJECT_quick");

    BuildResult result =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withEnvironment(environment)
            .withPluginClasspath()
            .withArguments("propertyTest", "--no-configuration-cache")
            .build();

    assertThat(result.task(":propertyTest").getOutcome()).isEqualTo(TaskOutcome.NO_SOURCE);
  }
}
