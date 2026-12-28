package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import dev.jagt.orchestrator.adapter.codehost.PipelineDriver;
import dev.jagt.orchestrator.adapter.codehost.RequestDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCliDriver;
import dev.jagt.orchestrator.adapter.codehost.cli.TokenVariables;
import dev.jagt.orchestrator.adapter.host.Executables;
import dev.jagt.orchestrator.port.host.HostMachine;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.port.reach.Reach;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Reads and re-runs a pipeline, closes a request, through {@code glab}, on the host the remote or
 * the configured name gives.
 */
@Component
public class GitLabCli extends HostCliDriver {

  public static final String ID = "gitlab";

  private final HostCli cli;
  private final PipelineDriver pipelines;
  private final RequestDriver requests;

  public GitLabCli(Processes processes, Reach reach, HostMachine host) {
    super();
    cli = cli(processes, reach, host);
    pipelines = new GitLabPipelines(cli);
    requests = new GitLabRequests(cli);
  }

  /** The {@code glab} every driver of this host asks through. */
  public static HostCli cli(Processes processes, Reach reach, HostMachine host) {
    return new HostCli(
        processes,
        reach,
        "glab",
        GitLabCli::login,
        TokenVariables.ofHost(host, "GITLAB_TOKEN", "GITLAB_ACCESS_TOKEN"));
  }

  private static List<String> login(String hostname) {
    String glab = quoted(Executables.resolve("glab"));
    String login = glab + " auth login --hostname " + quoted(hostname);
    return List.of("sh", "-c", login + " --device || " + login);
  }

  private static String quoted(String word) {
    return "'" + word.replace("'", "'\\''") + "'";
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
  protected HostCli hostCli() {
    return cli;
  }
}
