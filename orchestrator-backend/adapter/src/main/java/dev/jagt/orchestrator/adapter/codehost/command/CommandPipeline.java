package dev.jagt.orchestrator.adapter.codehost.command;

import dev.jagt.orchestrator.adapter.codehost.CodeHostDriver;
import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Any provider: the project's own command prints the state of a commit's pipeline and holds
 * whatever credential it needs.
 */
@Slf4j
@Component
public class CommandPipeline implements CodeHostDriver {

  public static final String ID = "command";

  private static final Duration HEAD_TIMEOUT = Duration.ofSeconds(10);

  private final Processes processes;
  private final CommandRun run;

  public CommandPipeline(Processes processes, Reach reach) {
    this.processes = processes;
    run = new CommandRun(processes, reach, ID);
  }

  @Override
  public String id() {
    return ID;
  }

  @Override
  public PipelineDriver pipelines() {
    return new CommandPipelines(run);
  }

  @Override
  public RequestDriver requests() {
    return new CommandRequests(run);
  }

  @Override
  public Answer<String> signedIn(HostSettings host, String hostname) {
    if (host.host().pipelineCommand().isEmpty()) {
      return Answer.unavailable();
    }
    String head = headOf(host);
    if (head.isEmpty()) {
      return Answer.failed(
          TokenUsage.NONE, host.key("pipelineCommand") + " has no commit to read: git HEAD unread");
    }
    return run.run(host, "pipelineCommand", host.host().pipelineCommand(), Map.of("{sha}", head));
  }

  private String headOf(HostSettings host) {
    try {
      Processes.Result result =
          processes.run(host.dir(), HEAD_TIMEOUT, List.of("git", "rev-parse", "HEAD"));
      return result.exitCode() == 0 ? result.stdout().strip() : "";
    } catch (IllegalStateException e) {
      log.atWarn()
          .setMessage("head commit read did not run")
          .addKeyValue("project", host.project())
          .addKeyValue("cause", e.toString())
          .log();
      return "";
    }
  }

  @Override
  public List<Problem> problems(HostSettings host) {
    String key = host.key("pipelineCommand");
    if (host.host().pipelineCommand().isEmpty()) {
      return List.of(
          new Problem(
              key,
              key + ": codeHost command needs a pipelineCommand printing the state of {sha}."));
    }
    return Executables.unresolved(Executables.resolve(host.host().pipelineCommand().getFirst()))
        ? List.of(
            new Problem(
                key,
                key
                    + ": '"
                    + host.host().pipelineCommand().getFirst()
                    + "' is not on PATH nor in the usual install directories."))
        : List.of();
  }
}
