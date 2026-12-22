package fitness.gradle.bind;

import java.io.File;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.execution.TaskExecutionGraph;
import org.gradle.api.file.RegularFile;
import org.gradle.api.provider.Provider;
import org.gradle.api.provider.SetProperty;
import org.gradle.api.specs.Spec;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.testing.jacoco.plugins.JacocoTaskExtension;
import org.gradle.testing.jacoco.tasks.JacocoReport;

/**
 * The one report merging the modules whose test task is in this build's graph with its JaCoCo agent
 * on, registered by the first row that needs it.
 */
final class MergedReport {

  static final String WHOLE_BUILD_TEST = "test";
  private static final String NAME = "testReachReport";

  private MergedReport() {}

  static Merged of(Project root) {
    List<Project> modules = List.copyOf(root.getAllprojects());
    SetProperty<String> ran = root.getObjects().setProperty(String.class);
    root.getGradle().getTaskGraph().whenReady(graph -> ran.set(reached(modules, graph)));
    Map<String, File> executions = new LinkedHashMap<>();
    Map<String, String> allClasses = new LinkedHashMap<>();
    for (Project module : modules) {
      executions.put(module.getPath(), execution(module));
      allClasses.put(module.getPath(), mainClasses(module));
    }
    Provider<Map<String, String>> classDirectories =
        ran.map(reached -> retained(allClasses, reached));
    boolean filtered = root.getGradle().getStartParameter().getTaskNames().contains("--tests");
    Spec<Task> wholeBuild =
        _ ->
            !filtered
                && !ran.get().isEmpty()
                && ran.get().stream().allMatch(path -> executions.get(path).exists());
    RegularFile xml =
        root.getLayout().getBuildDirectory().file("reports/test-reach/reach.xml").get();
    Wiring wiring = new Wiring(modules, ran, executions, classDirectories, xml, wholeBuild);
    TaskProvider<JacocoReport> report =
        root.getTasks().getNames().contains(NAME)
            ? root.getTasks().named(NAME, JacocoReport.class)
            : root.getTasks().register(NAME, JacocoReport.class, wiring::configure);
    return new Merged(report, xml, wholeBuild, modules, classDirectories);
  }

  private static List<String> reached(List<Project> modules, TaskExecutionGraph graph) {
    return modules.stream()
        .filter(module -> graph.hasTask(testPath(module)) && measured(module))
        .map(Project::getPath)
        .toList();
  }

  private static boolean measured(Project module) {
    JacocoTaskExtension agent =
        module
            .getTasks()
            .getByName(WHOLE_BUILD_TEST)
            .getExtensions()
            .findByType(JacocoTaskExtension.class);
    return agent != null && agent.isEnabled();
  }

  private static Map<String, String> retained(Map<String, String> all, Set<String> reached) {
    Map<String, String> directories = new LinkedHashMap<>(all);
    directories.keySet().retainAll(reached);
    return directories;
  }

  private static String mainClasses(Project module) {
    return module
        .getLayout()
        .getBuildDirectory()
        .dir("classes/java/main")
        .get()
        .getAsFile()
        .getPath();
  }

  private static String testPath(Project module) {
    return ":".equals(module.getPath())
        ? ":" + WHOLE_BUILD_TEST
        : module.getPath() + ":" + WHOLE_BUILD_TEST;
  }

  private static File execution(Project module) {
    return module.getLayout().getBuildDirectory().file("jacoco/test.exec").get().getAsFile();
  }

  record Merged(
      TaskProvider<JacocoReport> report,
      RegularFile xml,
      Spec<Task> wholeBuild,
      List<Project> modules,
      Provider<Map<String, String>> classDirectories) {}

  private record Wiring(
      List<Project> modules,
      SetProperty<String> ran,
      Map<String, File> executions,
      Provider<Map<String, String>> classDirectories,
      RegularFile xml,
      Spec<Task> wholeBuild) {

    void configure(JacocoReport task) {
      task.getExecutionData()
          .from(ran.map(reached -> reached.stream().map(executions::get).toList()));
      task.getClassDirectories().from(classDirectories.map(Map::values));
      task.getSourceDirectories()
          .from(
              modules.stream()
                  .map(module -> module.getLayout().getProjectDirectory().dir("src/main/java"))
                  .toList());
      task.getReports().getXml().getRequired().set(true);
      task.getReports().getHtml().getRequired().set(false);
      task.getReports().getXml().getOutputLocation().set(xml);
      task.onlyIf(wholeBuild);
      task.mustRunAfter(
          modules.stream().map(module -> module.getTasks().named(WHOLE_BUILD_TEST)).toList());
    }
  }
}
