package dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api;

import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi.api;
import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabPipelineDeployJob.found;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** The green deploy job of the newest pipelines on a commit holding a sha. */
public final class GitLabDeployJobs {

  private static final int NEWEST = 20;

  private final HostCli cli;
  private final GitLabPipelineDeployJob inPipeline;

  public GitLabDeployJobs(HostCli cli) {
    this.cli = cli;
    inPipeline = new GitLabPipelineDeployJob(cli);
  }

  /** {@code project}'s id is the sha the job must hold. */
  public Answer<DeployJob> on(HostAddress project) {
    return HostAnswers.then(candidates(project), pipelines -> firstHolding(project, pipelines));
  }

  private Answer<List<GitLabDeployJobReplies.Pipeline>> candidates(HostAddress project) {
    return HostAnswers.then(
        listed(project, "/pipelines?sha=" + project.id() + "&status=success&per_page=1"),
        own ->
            HostAnswers.then(
                listed(project, "/pipelines?status=success&per_page=" + NEWEST),
                newest -> found(Stream.concat(own.stream(), newest.stream()).distinct().toList())));
  }

  private Answer<List<GitLabDeployJobReplies.Pipeline>> listed(HostAddress project, String path) {
    return cli.parsed(
        cli.run(project.hostname(), api(project, path)), GitLabDeployJobReplies::pipelines);
  }

  private Answer<DeployJob> firstHolding(
      HostAddress project, List<GitLabDeployJobReplies.Pipeline> pipelines) {
    return HostAnswers.firstFound(pipelines, pipeline -> hit(project, pipeline));
  }

  private Answer<Optional<DeployJob>> hit(
      HostAddress project, GitLabDeployJobReplies.Pipeline pipeline) {
    HostAddress address = new HostAddress(project.hostname(), project.project(), pipeline.id());
    return HostAnswers.then(
        holds(project, pipeline),
        held -> held ? inPipeline.in(address, pipeline.sha(), 0) : found(Optional.empty()));
  }

  private Answer<Boolean> holds(HostAddress project, GitLabDeployJobReplies.Pipeline pipeline) {
    if (pipeline.sha().startsWith(project.id())) {
      return found(true);
    }
    return cli.parsed(
        cli.run(
            project.hostname(),
            api(
                project,
                "/repository/merge_base?refs[]=" + project.id() + "&refs[]=" + pipeline.sha())),
        said -> GitLabPipelineReplies.mergeBaseIs(said, project.id()));
  }
}
