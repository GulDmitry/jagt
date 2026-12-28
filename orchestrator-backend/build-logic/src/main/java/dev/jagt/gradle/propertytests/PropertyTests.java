package dev.jagt.gradle.propertytests;

import dev.jagt.gradle.quick.QuickRun;
import java.util.List;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.internal.tasks.testing.filter.DefaultTestFilter;
import org.gradle.api.plugins.JavaBasePlugin;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.testing.Test;

/**
 * The jqwik properties in a task of their own beside the other suites (0139). An unfiltered `test`
 * is finalized by it; a `--tests` filter narrows `test` alone, so it must not trigger them.
 */
public final class PropertyTests implements Plugin<Project> {

  public static final String TASK = "propertyTest";

  @Override
  public void apply(Project project) {
    project.getPluginManager().withPlugin("java", _ -> wire(project));
  }

  private static void wire(Project project) {
    SourceSet tests = project.getExtensions().getByType(SourceSetContainer.class).getByName("test");
    TaskProvider<Test> properties =
        project.getTasks().register(TASK, Test.class, task -> describe(project, task, tests));
    TaskProvider<Test> test = project.getTasks().named("test", Test.class);
    test.configure(task -> followBy(project, task, test));
    project.getTasks().named("check").configure(check -> check.dependsOn(properties));
  }

  private static void describe(Project project, Test task, SourceSet tests) {
    task.setGroup(JavaBasePlugin.VERIFICATION_GROUP);
    task.setDescription("Runs the jqwik property tests, split from test, off its path.");
    task.setTestClassesDirs(tests.getOutput().getClassesDirs());
    task.setClasspath(tests.getRuntimeClasspath());
    task.useJUnitPlatform(options -> options.includeEngines("jqwik"));
    task.setEnabled(!QuickRun.requested(project.getProviders()));
  }

  private static void followBy(Project project, Test task, TaskProvider<Test> test) {
    task.useJUnitPlatform(options -> options.excludeEngines("jqwik"));
    task.finalizedBy(project.provider(() -> finalizersOf(test.get(), TASK)));
  }

  static List<String> finalizersOf(Test test, String propertyTask) {
    // Only the internal class holds the patterns `--tests` sets.
    DefaultTestFilter filter = (DefaultTestFilter) test.getFilter();
    boolean filtered =
        !filter.getCommandLineIncludePatterns().isEmpty() || !filter.getIncludePatterns().isEmpty();
    return filtered ? List.of() : List.of(propertyTask);
  }
}
