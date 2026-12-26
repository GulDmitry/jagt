package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public final class FakeProcesses extends IssuedCommandsModel implements Processes {

  private static final Result UNANSWERED = new Result(1, "", "unanswered");

  private final List<Rule> rules = new ArrayList<>();
  private @Nullable RuntimeException failure;
  private @Nullable Process started;

  public FakeProcesses answering(Result result, String... parts) {
    rules.add(new Rule(List.of(parts), List.of(result)));
    return this;
  }

  public FakeProcesses answeringInTurn(Result first, Result... then) {
    List<Result> results = new ArrayList<>(List.of(first));
    results.addAll(List.of(then));
    rules.add(new Rule(List.of(), results));
    return this;
  }

  public FakeProcesses failing(RuntimeException cause) {
    failure = cause;
    return this;
  }

  @Override
  public Result run(@Nullable Path workingDir, Duration timeout, List<String> command) {
    return answer(workingDir, command);
  }

  @Override
  public Result run(
      @Nullable Path workingDir, Duration timeout, Map<String, String> env, List<String> command) {
    return answer(workingDir, command);
  }

  @Override
  public Result run(
      @Nullable Path workingDir,
      Duration timeout,
      Map<String, String> env,
      String stdin,
      List<String> command) {
    return answer(workingDir, command);
  }

  public FakeProcesses starting(Process process) {
    started = process;
    return this;
  }

  @Override
  public Process start(@Nullable Path workingDir, List<String> command) {
    remember(command);
    if (started == null) {
      throw new UnsupportedOperationException();
    }
    return started;
  }

  @Override
  public Reading<Running> process(long pid) {
    return new Reading.Gone<>();
  }

  private Result answer(@Nullable Path workingDir, List<String> command) {
    List<List<String>> earlier = remember(workingDir, command);
    if (failure != null) {
      throw failure;
    }
    return rules.reversed().stream()
        .filter(rule -> rule.matches(command))
        .findFirst()
        .map(rule ->
            rule.results()
                .get(
                    Math.min(
                        (int) earlier.stream().filter(rule::matches).count(),
                        rule.results().size() - 1)))
        .orElse(UNANSWERED);
  }

  private record Rule(List<String> parts, List<Result> results) {

    boolean matches(List<String> command) {
      return command.containsAll(parts);
    }
  }
}
