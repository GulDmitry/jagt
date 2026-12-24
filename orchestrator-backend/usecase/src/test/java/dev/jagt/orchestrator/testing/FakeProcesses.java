package dev.jagt.orchestrator.testing;

import java.nio.file.Path;
import java.util.List;

/** Every command succeeds with no output, but for the one that names the repository's folders. */
public final class FakeProcesses extends FakeCommands {

  private static final Result CLEAN = new Result(0, "", "");

  private final Result folders;

  public FakeProcesses(Path folder) {
    super();
    folders = new Result(0, folder + "\n" + folder, "");
  }

  @Override
  protected Result answer(List<String> command) {
    return command.contains("rev-parse") ? folders : CLEAN;
  }
}
