package dev.jagt.orchestrator.adapter.codehost.cli;

import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import tools.jackson.core.JacksonException;

/** A host's own CLI, signed in as whoever runs jagt. */
public final class HostCli {

  private static final Duration TIMEOUT = Duration.ofSeconds(30);

  private final Processes processes;
  private final Reach reach;
  private final String cli;
  private final HostSignIn signIn;

  /**
   * {@code login} gives the whole command of the CLI's own interactive login on a host; {@code
   * tokens} the environment variables the CLI reads a token from instead.
   */
  public HostCli(
      Processes processes,
      Reach reach,
      String cli,
      Function<String, List<String>> login,
      TokenVariables tokens) {
    this.processes = processes;
    this.reach = reach;
    this.cli = cli;
    this.signIn = new HostSignIn(processes, reach, cli, login, tokens);
  }

  public Answer<String> run(String hostname, List<String> arguments) {
    return run(hostname, arguments, command -> processes.run(null, TIMEOUT, command));
  }

  /** As {@link #run(String, List)}, with {@code stdin} written to the CLI's input. */
  public Answer<String> run(String hostname, List<String> arguments, String stdin) {
    return run(
        hostname, arguments, command -> processes.run(null, TIMEOUT, Map.of(), stdin, command));
  }

  private Answer<String> run(
      String hostname, List<String> arguments, Function<List<String>, Processes.Result> execution) {
    List<String> command = new ArrayList<>(List.of(Executables.resolve(cli)));
    command.addAll(arguments);
    try {
      Processes.Result result = execution.apply(command);
      if (result.exitCode() == 0) {
        reach.reached(cli, hostname);
        return new Answer<>(
            Optional.of(result.stdout().isBlank() ? result.stderr() : result.stdout()),
            TokenUsage.NONE);
      }
      if (result.stderr().contains("404") && !signIn.signedIn(hostname)) {
        return signIn.signedOut(hostname);
      }
      return signIn.refusal(hostname, result);
    } catch (IllegalStateException e) {
      if (Executables.unresolved(Executables.resolve(cli))) {
        return signIn.unreached(hostname, List.of(), cli + " is not installed");
      }
      return Answer.failed(
          TokenUsage.NONE, cli + " did not run: " + OneLine.clipped(e.getMessage()));
    }
  }

  public Answer<String> authenticated(String hostname) {
    return signIn.authenticated(hostname);
  }

  public <T> Answer<T> parsed(Answer<String> output, Function<String, T> reader) {
    if (output.facts().isEmpty()) {
      return new Answer<>(Optional.empty(), TokenUsage.NONE, output.failure(), 0, output.reach());
    }
    try {
      return new Answer<>(Optional.of(reader.apply(output.facts().get())), TokenUsage.NONE);
    } catch (JacksonException _) {
      return Answer.failed(TokenUsage.NONE, cli + " gave output that is not JSON");
    }
  }

  public Answer<CommitPipeline> newestSince(
      String hostname,
      List<String> newestRead,
      Function<String, BranchTip> newest,
      String sha,
      Function<BranchTip, Answer<String>> ancestry,
      Predicate<String> holds) {
    return HostAnswers.then(
        parsed(run(hostname, newestRead), newest),
        tip -> tip.since(this, sha, () -> ancestry.apply(tip), holds));
  }

  public List<Problem> missing(String key) {
    return Executables.unresolved(Executables.resolve(cli))
        ? List.of(
            new Problem(
                key,
                key
                    + ": codeHost needs `"
                    + cli
                    + "`, which is not on PATH nor in the usual"
                    + " install directories. Install it, or choose another codeHost."))
        : List.of();
  }
}
