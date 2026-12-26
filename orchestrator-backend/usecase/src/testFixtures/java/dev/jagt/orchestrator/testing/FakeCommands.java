package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public class FakeCommands implements Processes {

  private final Map<List<String>, Result> answers = new HashMap<>();

  public FakeCommands answering(List<String> command, Result result) {
    answers.put(command, result);
    return this;
  }

  @Override
  public Result run(@Nullable Path workingDir, Duration timeout, List<String> command) {
    return answer(command);
  }

  @Override
  public Result run(
      @Nullable Path workingDir, Duration timeout, Map<String, String> env, List<String> command) {
    return answer(command);
  }

  @Override
  public Result run(
      @Nullable Path workingDir,
      Duration timeout,
      Map<String, String> env,
      String stdin,
      List<String> command) {
    return answer(command);
  }

  @Override
  public Process start(@Nullable Path workingDir, List<String> command) {
    answer(command);
    return new FakeHeldProcess();
  }

  @Override
  public Reading<Running> process(long pid) {
    return new Reading.Gone<>();
  }

  @Override
  public Process runDetached(@Nullable Path workingDir, List<String> command) {
    answer(command);
    return new FakeHeldProcess();
  }

  protected Result answer(List<String> command) {
    Result result = answers.get(command);
    if (result == null) {
      throw new CommandFailed("Failed to start command: " + String.join(" ", command));
    }
    return result;
  }
}
