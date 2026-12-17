package dev.jagt.orchestrator.adapter.codehost.cli.github;

import dev.jagt.orchestrator.adapter.codehost.CodeHostDriver;
import dev.jagt.orchestrator.adapter.codehost.HostSettings;
import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Reads and re-runs a pipeline and closes a request through {@code gh}; every call names its host,
 * so an Enterprise host answers.
 */
@Component
public class GitHubCli implements CodeHostDriver {

  public static final String ID = "github";

  private final HostCli cli;
  private final PipelineDriver pipelines;
  private final RequestDriver requests;

  public GitHubCli(Processes processes, Reach reach) {
    cli = cli(processes, reach);
    pipelines = new GitHubPipelines(cli);
    requests = new GitHubRequests(cli);
  }

  /** The {@code gh} every driver of this host asks through. */
  public static HostCli cli(Processes processes, Reach reach) {
    return new HostCli(
        processes,
        reach,
        "gh",
        hostname ->
            List.of(
                "env", "GH_BROWSER=true", "gh", "auth", "login", "--hostname", hostname, "--web"));
  }

  @Override
  public String id() {
    return ID;
  }

  @Override
  public PipelineDriver pipelines() {
    return pipelines;
  }

  @Override
  public RequestDriver requests() {
    return requests;
  }

  @Override
  public List<Problem> problems(HostSettings host) {
    return cli.missing(host.selectedBy());
  }
}
