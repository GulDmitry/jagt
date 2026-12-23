package fitness.gradle.check;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.gradle.testkit.runner.GradleRunner;

record TestFitnessBuildBuilder(Path project, String row, String sbomTask, String inheritedPath) {

  private static final String SCAN_ROW =
      "scan: { engine: tool, tool: osv-scanner, measure: known-vulnerabilities, governs: "
          + "security-scan, max: 0 }";

  TestFitnessBuildBuilder(Path project) {
    this(project, SCAN_ROW, "", "");
  }

  TestFitnessBuildBuilder row(String row) {
    return new TestFitnessBuildBuilder(project, row, sbomTask, inheritedPath);
  }

  TestFitnessBuildBuilder sbom() {
    return new TestFitnessBuildBuilder(
        project,
        row,
        """
        gradle.projectsEvaluated {
            tasks.named('fitnessVulnerabilities') { sbom = file('sbom.json') }
        }
        """,
        inheritedPath);
  }

  TestFitnessBuildBuilder reportingTask() {
    return new TestFitnessBuildBuilder(
        project,
        row,
        """
        tasks.register('writeReport') {
            def report = layout.buildDirectory.file('report.txt')
            outputs.file(report)
            doLast {
                report.get().asFile.parentFile.mkdirs()
                report.get().asFile.text = 'one\\ntwo\\n'
            }
        }
        """,
        inheritedPath);
  }

  TestFitnessBuildBuilder keepingSystemPath() {
    return new TestFitnessBuildBuilder(project, row, sbomTask, ":" + System.getenv("PATH"));
  }

  TestFitnessBuildBuilder scanner(String script) throws IOException {
    Path bin = Files.createDirectories(project.resolve("bin"));
    Files.writeString(bin.resolve("osv-scanner"), script).toFile().setExecutable(true);
    return this;
  }

  GradleRunner build() throws IOException {
    Files.writeString(project.resolve("settings.gradle"), "rootProject.name = 'sample'");
    Files.writeString(
        project.resolve("fitness.yml"),
        "schema: 1\nsecurity:\n  security:\n    integrity:\n      " + row + "\n");
    Files.writeString(
        project.resolve("build.gradle"),
        "plugins { id 'java'; id 'fitness' }\n"
            + "fitness { file = layout.projectDirectory.file('fitness.yml') }\n"
            + sbomTask);
    Files.writeString(project.resolve("sbom.json"), "{}");
    Map<String, String> environment = new HashMap<>(System.getenv());
    environment.put("PATH", Files.createDirectories(project.resolve("bin")) + inheritedPath);
    return GradleRunner.create()
        .withProjectDir(project.toFile())
        .withPluginClasspath()
        .withEnvironment(environment);
  }
}
