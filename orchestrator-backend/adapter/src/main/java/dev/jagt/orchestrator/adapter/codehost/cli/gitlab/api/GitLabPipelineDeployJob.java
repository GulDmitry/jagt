package dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api;

import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi.api;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * The green deploy job of one pipeline, those of the child pipelines its trigger bridges start
 * included, each read against the project it ran in.
 */
@RequiredArgsConstructor
final class GitLabPipelineDeployJob {

  private static final int DEEPEST_CHILD = 3;

  private final HostCli cli;

  Answer<Optional<DeployJob>> in(HostAddress pipeline, String commit, int depth) {
    return HostAnswers.then(
        cli.parsed(
            cli.run(
                pipeline.hostname(),
                api(
                    pipeline,
                    "/pipelines/" + pipeline.id() + "/jobs?scope[]=success&per_page=100")),
            output -> GitLabDeployJobReplies.deployJob(output, commit)),
        job -> job.isPresent() ? found(job) : throughBridges(pipeline, commit, depth));
  }

  static <T> Answer<T> found(T facts) {
    return new Answer<>(Optional.of(facts), TokenUsage.NONE);
  }

  private Answer<Optional<DeployJob>> throughBridges(
      HostAddress pipeline, String commit, int depth) {
    if (depth >= DEEPEST_CHILD) {
      return found(Optional.empty());
    }
    return HostAnswers.then(
        cli.parsed(
            cli.run(
                pipeline.hostname(),
                api(pipeline, "/pipelines/" + pipeline.id() + "/bridges?per_page=100")),
            GitLabPipelineReplies::succeededBridges),
        bridges -> inChildren(pipeline, bridges, commit, depth));
  }

  private Answer<Optional<DeployJob>> inChildren(
      HostAddress parent, List<GitLabPipelineReplies.Bridge> bridges, String commit, int depth) {
    List<GitLabPipelineReplies.Bridge> children = new ArrayList<>(bridges);
    children.removeIf(bridge -> !bridge.hasChild());
    for (GitLabPipelineReplies.Bridge bridge : children) {
      Answer<Optional<DeployJob>> child = inChild(parent, bridge, commit, depth);
      if (child.facts().isEmpty() || child.facts().get().isPresent()) {
        return child;
      }
    }
    return found(Optional.empty());
  }

  private Answer<Optional<DeployJob>> inChild(
      HostAddress parent, GitLabPipelineReplies.Bridge bridge, String commit, int depth) {
    return in(
        new HostAddress(parent.hostname(), bridge.projectId(), bridge.pipelineId()),
        commit,
        depth + 1);
  }
}
