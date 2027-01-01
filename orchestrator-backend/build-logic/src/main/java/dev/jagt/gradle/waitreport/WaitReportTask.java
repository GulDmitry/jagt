package dev.jagt.gradle.waitreport;

import java.nio.file.Path;
import java.time.Clock;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;

/** Prints a task's wall clock, agent active time and human wait by reason; reads only. */
public abstract class WaitReportTask extends DefaultTask {

  @Internal
  public abstract RegularFileProperty getStateFile();

  @Internal
  public abstract Property<String> getTaskId();

  @Option(option = "task", description = "The task's id or alias.")
  public void setTask(String idOrAlias) {
    getTaskId().set(idOrAlias);
  }

  @Option(option = "state", description = "The state.json to read.")
  public void setStatePath(String path) {
    getStateFile().set(getProject().file(path));
  }

  @TaskAction
  void report() {
    Path state = getStateFile().get().getAsFile().toPath();
    TaskWaitRecord record = TaskWaitRecord.read(state, getTaskId().get());
    AgentActivity agent = AgentActivity.of(record.logs());
    Downtimes downtimes = Downtimes.read(state.resolveSibling("downtimes"));
    new WaitReport(record, agent, downtimes, Clock.systemUTC().instant())
        .lines()
        .forEach(line -> getLogger().quiet(line));
  }
}
