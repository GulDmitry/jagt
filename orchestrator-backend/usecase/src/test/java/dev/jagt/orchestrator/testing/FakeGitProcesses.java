package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.service.git.GitCommands;
import dev.jagt.orchestrator.service.git.TransportReach;
import dev.jagt.orchestrator.service.reach.ReachLedger;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Answers each git command only as scripted, exit 1 with no output otherwise, and records them. */
public final class FakeGitProcesses implements Processes {

  private static final Result UNSCRIPTED = new Result(1, "", "");

  private final Map<String, Result> answers = new HashMap<>();
  private final List<String> ran = new ArrayList<>();

  public FakeGitProcesses answer(Path dir, String command, int exitCode, String stdout) {
    answers.put(dir + "|" + command, new Result(exitCode, stdout, ""));
    return this;
  }

  public List<String> ran() {
    return List.copyOf(ran);
  }

  public GitCommands commands() {
    return new GitCommands(
        this, _ -> Optional.empty(), new TransportReach(new ReachLedger(), this));
  }

  private Result respond(@Nullable Path workingDir, List<String> command) {
    String key = workingDir + "|" + String.join(" ", command);
    ran.add(key);
    return answers.getOrDefault(key, UNSCRIPTED);
  }

  @Override
  public Result run(@Nullable Path workingDir, Duration timeout, List<String> command) {
    return respond(workingDir, command);
  }

  @Override
  public Result run(
      @Nullable Path workingDir, Duration timeout, Map<String, String> env, List<String> command) {
    return respond(workingDir, command);
  }

  @Override
  public Result run(
      @Nullable Path workingDir,
      Duration timeout,
      Map<String, String> env,
      String stdin,
      List<String> command) {
    return respond(workingDir, command);
  }

  @Override
  public Process start(@Nullable Path workingDir, List<String> command) {
    throw new UnsupportedOperationException(String.join(" ", command));
  }

  @Override
  public Reading<Running> process(long pid) {
    throw new UnsupportedOperationException();
  }

  @Override
  public Process runDetached(@Nullable Path workingDir, List<String> command) {
    throw new UnsupportedOperationException(String.join(" ", command));
  }
}
