package dev.jagt.gradle.testsfor;

import java.util.Arrays;
import java.util.List;
import javax.inject.Inject;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.provider.ProviderFactory;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;
import org.gradle.api.tasks.options.Option;

@UntrackedTask(because = "reads the working tree and prints a selection")
public abstract class TestsForTask extends DefaultTask {

  @Inject
  protected abstract ProviderFactory getProviders();

  @Internal
  public abstract DirectoryProperty getBackend();

  @Input
  @Optional
  @Option(option = "paths", description = "Comma-separated changed paths; none means this branch.")
  public abstract Property<String> getPaths();

  @Input
  @Option(option = "base", description = "The branch the change is measured against.")
  public abstract Property<String> getBase();

  @TaskAction
  void print() {
    Timeout timeout = Timeout.on(getProviders().environmentVariable("PATH").getOrElse(""));
    TestsFor testsFor = TestsFor.in(getBackend().get().getAsFile().toPath(), timeout);
    if (timeout.missing()) {
      getLogger().error("tests-for: no timeout or gtimeout on PATH; lines print without a limit");
    }
    List<String> paths =
        getPaths().isPresent()
            ? testsFor.resolve(Arrays.asList(getPaths().get().split(",")), getBase().get())
            : testsFor.changedAgainst(getBase().get());
    TestsFor.Plan plan = testsFor.plan(paths);
    plan.lines().forEach(line -> getLogger().quiet(line));
    plan.unreached().forEach(path -> getLogger().error("tests-for: no suite reaches " + path));
    plan.batch().forEach(suite -> getLogger().quiet("batch: " + suite));
    testsFor.reads(paths).forEach(file -> getLogger().quiet("read: " + file));
  }
}
