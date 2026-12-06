package dev.jagt.orchestrator.adapter.codehost.command;

import dev.jagt.orchestrator.adapter.codehost.CodeHostDriver;
import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Any provider: the project's own command prints the state of a commit's pipeline and holds
 * whatever credential it needs.
 */
@Component
public class CommandPipeline implements CodeHostDriver {

  public static final String ID = "command";

  private final CommandRun run;

  public CommandPipeline(Processes processes, Reach reach) {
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
