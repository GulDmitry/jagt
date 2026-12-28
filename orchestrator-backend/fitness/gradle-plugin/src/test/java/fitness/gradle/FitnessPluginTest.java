package fitness.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FitnessPluginTest {

  @TempDir private Path project;

  @Test
  void handsTheSuiteItsHangGuardAtThreeTimesItsCeilingAndCheckstyleItsNumber() throws IOException {
    Files.writeString(project.resolve("settings.gradle"), "rootProject.name = 'sample'");
    Files.writeString(
        project.resolve("fitness.yml"),
        """
        schema: 1
        technical:
          maintainability:
            analysability:
              checkstyle: { engine: tool, tool: checkstyle, measure: warnings, governs: linter, max: 3 }
        operational:
          performance-efficiency:
            time-behaviour:
              suite-minutes: { engine: tool, tool: gradle, per: suite, measure: minutes, governs: size, max: 7 }
        """);
    Files.writeString(
        project.resolve("build.gradle"),
        """
        plugins { id 'java'; id 'checkstyle'; id 'fitness' }
        fitness { file = layout.projectDirectory.file('fitness.yml') }
        gradle.projectsEvaluated {
            tasks.register('show') { doLast { println "limits=${tasks.test.timeout.get()} ${checkstyle.maxWarnings}" } }
        }
        """);

    String output =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments("show", "-q")
            .build()
            .getOutput();

    assertThat(output).contains("limits=PT21M 3");
  }

  @Test
  void theTestReachReportMergesOnlyTheModulesWhoseTestsRanInThisBuild() throws IOException {
    Files.writeString(
        project.resolve("settings.gradle"), "rootProject.name = 'sample'\ninclude 'ran', 'idle'");
    Files.writeString(
        project.resolve("fitness.yml"),
        """
        schema: 1
        technical:
          maintainability:
            testability:
              test-reach: { engine: tool, tool: jacoco, measure: unreached-classes-with-branch, governs: count, max: 0 }
        """);
    Files.writeString(
        project.resolve("build.gradle"),
        """
        plugins { id 'java'; id 'jacoco'; id 'fitness' }
        fitness { file = layout.projectDirectory.file('fitness.yml') }
        subprojects { apply plugin: 'java'; apply plugin: 'jacoco' }
        tasks.register('show') {
            mustRunAfter(':ran:test')
            doLast {
                println "graph=${gradle.taskGraph.allTasks*.path} exists=${file("ran/build/jacoco/test.exec").exists()}"; println "merged=${tasks.testReachReport.executionData.files*.parentFile*.parentFile*.parentFile*.name.sort()}"
            }
        }
        """);
    for (String module : new String[] {"ran", "idle"}) {
      Files.createDirectories(project.resolve(module + "/build/jacoco"));
      Files.writeString(
          project.resolve(module + "/build/jacoco/test.exec"), "left by an earlier filtered run");
    }

    String output =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments(":ran:test", "show", "-q")
            .build()
            .getOutput();

    assertThat(output).contains("merged=[ran]");
  }

  @Test
  void theTestReachReportIsSkippedWhenOneMeasuredModuleTestsDoNotRunInThisBuild()
      throws IOException {
    Files.writeString(
        project.resolve("settings.gradle"), "rootProject.name = 'sample'\ninclude 'ran', 'idle'");
    Files.writeString(
        project.resolve("fitness.yml"),
        """
        schema: 1
        technical:
          maintainability:
            testability:
              test-reach: { engine: tool, tool: jacoco, measure: unreached-classes-with-branch, governs: count, max: 0 }
        """);
    Files.writeString(
        project.resolve("build.gradle"),
        """
        plugins { id 'java'; id 'jacoco'; id 'fitness' }
        fitness { file = layout.projectDirectory.file('fitness.yml') }
        subprojects { apply plugin: 'java'; apply plugin: 'jacoco' }
        tasks.register('seed') {
            mustRunAfter(':ran:test')
            doLast {
                file('ran/build/jacoco').mkdirs()
                file('ran/build/jacoco/test.exec').text = 'written by a run'
            }
        }
        gradle.projectsEvaluated { tasks.named('testReachReport') { mustRunAfter('seed') } }
        """);
    Files.createDirectories(project.resolve("idle"));
    Files.createDirectories(project.resolve("ran/src/main/java"));
    Files.writeString(project.resolve("ran/src/main/java/Gate.java"), "class Gate {}");

    BuildResult result =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments(
                ":ran:classes", ":ran:test", "seed", "testReachReport", "testReachCheck", "-q")
            .build();

    assertThat(result.task(":testReachReport").getOutcome()).isEqualTo(TaskOutcome.SKIPPED);
    assertThat(result.task(":testReachCheck").getOutcome()).isEqualTo(TaskOutcome.SKIPPED);
  }

  @Test
  void theTestReachReportMergesNoModuleWhoseJacocoAgentIsOff() throws IOException {
    Files.writeString(
        project.resolve("settings.gradle"), "rootProject.name = 'sample'\ninclude 'ran'");
    Files.writeString(
        project.resolve("fitness.yml"),
        """
        schema: 1
        technical:
          maintainability:
            testability:
              test-reach: { engine: tool, tool: jacoco, measure: unreached-classes-with-branch, governs: count, max: 0 }
        """);
    Files.writeString(
        project.resolve("build.gradle"),
        """
        plugins { id 'java'; id 'jacoco'; id 'fitness' }
        fitness { file = layout.projectDirectory.file('fitness.yml') }
        subprojects { apply plugin: 'java'; apply plugin: 'jacoco'; test { jacoco.enabled = false } }
        tasks.register('show') {
            mustRunAfter(':ran:test')
            doLast { println "merged=${tasks.testReachReport.executionData.files*.parentFile*.parentFile*.parentFile*.name.sort()}" }
        }
        """);
    Files.createDirectories(project.resolve("ran/build/jacoco"));
    Files.writeString(project.resolve("ran/build/jacoco/test.exec"), "left by a covered run");

    String output =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments(":ran:test", "show", "-q")
            .build()
            .getOutput();

    assertThat(output).contains("merged=[]");
  }

  @Test
  void limitsNoTaskAndRegistersNoTimeRowWhenTheBuildIsUntimed() throws IOException {
    Files.writeString(project.resolve("settings.gradle"), "rootProject.name = 'sample'");
    Files.writeString(
        project.resolve("fitness.yml"),
        """
        schema: 1
        operational:
          performance-efficiency:
            time-behaviour:
              suite-minutes: { engine: tool, tool: gradle, per: suite, measure: minutes, governs: size, max: 7 }
              gate-minutes: { engine: tool, tool: gradle, task: slow, per: gate, measure: minutes, governs: size, max: 5 }
              unlimited-runs: { engine: tool, tool: gradle, measure: runs-without-time-limit, governs: count, max: 0 }
        """);
    Files.writeString(
        project.resolve("build.gradle"),
        """
        plugins { id 'java'; id 'fitness' }
        fitness { file = layout.projectDirectory.file('fitness.yml'); timed = false }
        tasks.register('slow')
        gradle.projectsEvaluated {
            tasks.register('show') {
                def checks = tasks.names.findAll { it.startsWith('fitness') }.sort()
                doLast { println "limits=${tasks.test.timeout.orNull} ${tasks.slow.timeout.orNull} ${checks}" }
            }
        }
        """);

    String output =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments("show", "-q")
            .build()
            .getOutput();

    assertThat(output)
        .contains("limits=null null [fitness, fitnessFitnessFunctions, fitnessRequirements]");
  }

  @Test
  void theTestTaskReadsEveryTrackedFileOfTheRepository() throws Exception {
    Files.writeString(project.resolve("settings.gradle"), "rootProject.name = 'sample'");
    Files.writeString(
        project.resolve("fitness.yml"),
        """
        schema: 1
        technical:
          maintainability:
            analysability:
              checkstyle: { engine: tool, tool: checkstyle, measure: warnings, governs: linter, max: 3 }
        """);
    Files.writeString(
        project.resolve("build.gradle"),
        """
        plugins { id 'java'; id 'checkstyle'; id 'fitness' }
        fitness { file = layout.projectDirectory.file('fitness.yml') }
        gradle.projectsEvaluated {
            tasks.register('show') { doLast { println "inputs=${tasks.test.inputs.files.files*.name.sort()}" } }
        }
        """);
    Files.writeString(project.resolve("check.sh"), "echo");
    Files.writeString(project.resolve("untracked.txt"), "x");
    new ProcessBuilder("git", "init", "-q", project.toString()).inheritIO().start().waitFor();
    new ProcessBuilder("git", "-C", project.toString(), "add", "check.sh", "fitness.yml")
        .inheritIO()
        .start()
        .waitFor();

    String output =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments("show", "-q")
            .build()
            .getOutput();

    assertThat(output).contains("check.sh", "fitness.yml").doesNotContain("untracked.txt");
  }

  @Test
  void realisesNoCheckstyleTaskWhenOneBuildOnlyConfigures() throws IOException {
    Files.writeString(project.resolve("settings.gradle"), "rootProject.name = 'sample'");
    Files.writeString(
        project.resolve("fitness.yml"),
        """
        schema: 1
        technical:
          maintainability:
            analysability:
              checkstyle: { engine: tool, tool: checkstyle, measure: warnings, governs: linter, max: 3 }
        """);
    Files.writeString(
        project.resolve("build.gradle"),
        """
        plugins { id 'java'; id 'checkstyle'; id 'fitness' }
        fitness { file = layout.projectDirectory.file('fitness.yml') }
        tasks.withType(Checkstyle).configureEach { throw new GradleException("realised " + name) }
        """);

    String output =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments("help")
            .build()
            .getOutput();

    assertThat(output).contains("BUILD SUCCESSFUL");
  }

  @Test
  void recordsTheMinutesOneGateTaskTookForTheFitnessReport() throws IOException {
    Files.writeString(project.resolve("settings.gradle"), "rootProject.name = 'sample'");
    Files.writeString(
        project.resolve("fitness.yml"),
        """
        schema: 1
        operational:
          performance-efficiency:
            time-behaviour:
              gate-minutes: { engine: tool, tool: gradle, task: slow, per: gate, measure: minutes, governs: size, max: 5 }
        """);
    Files.writeString(
        project.resolve("build.gradle"),
        """
        plugins { id 'java'; id 'fitness' }
        fitness { file = layout.projectDirectory.file('fitness.yml') }
        tasks.register('slow') { doLast { println 'slow' } }
        """);

    GradleRunner.create()
        .withProjectDir(project.toFile())
        .withPluginClasspath()
        .withArguments("slow")
        .build();

    assertThat(project.resolve("build/fitness/last-values/gate-minutes")).hasContent("1");
  }

  @Test
  void refusesOneToolRowItHasNoMeasureFor() throws IOException {
    Files.writeString(project.resolve("settings.gradle"), "rootProject.name = 'sample'");
    Files.writeString(
        project.resolve("fitness.yml"),
        """
        schema: 1
        technical:
          maintainability:
            analysability:
              mystery: { engine: tool, tool: unknown, measure: anything, governs: count, max: 0 }
        """);
    Files.writeString(
        project.resolve("build.gradle"),
        """
        plugins { id 'java'; id 'fitness' }
        fitness { file = layout.projectDirectory.file('fitness.yml') }
        """);

    String output =
        GradleRunner.create()
            .withProjectDir(project.toFile())
            .withPluginClasspath()
            .withArguments("tasks")
            .buildAndFail()
            .getOutput();

    assertThat(output).contains("fitness: no measure for mystery");
  }
}
