package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi.api;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabApi;
import dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api.GitLabPipelineReplies;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.service.OneLine;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;

/**
 * The failed jobs of a pipeline, those of the child pipelines its failed trigger bridges start
 * included, each read against the project it ran in.
 */
@RequiredArgsConstructor
final class GitLabFailedJobs {

  private static final int DEEPEST_CHILD = 3;
  private static final String SCRIPT_FAILURE = "script_failure";

  private final HostCli cli;

  Answer<List<FailedJob>> of(HostAddress pipeline) {
    return in(pipeline, 0);
  }

  private Answer<List<FailedJob>> in(HostAddress pipeline, int depth) {
    return HostAnswers.then(
        own(pipeline), jobs -> jobs.isEmpty() ? throughBridges(pipeline, depth) : found(jobs));
  }

  private Answer<List<FailedJob>> own(HostAddress pipeline) {
    return HostAnswers.then(
        cli.parsed(
            cli.run(pipeline.hostname(), GitLabApi.failedJobsOf(pipeline)),
            GitLabPipelineReplies::jobs),
        jobs -> found(jobs.stream().map(job -> read(pipeline, job)).toList()));
  }

  private Answer<List<FailedJob>> throughBridges(HostAddress pipeline, int depth) {
    return HostAnswers.then(
        cli.parsed(
            cli.run(
                pipeline.hostname(),
                api(pipeline, "/pipelines/" + pipeline.id() + "/bridges?per_page=100")),
            GitLabPipelineReplies::failedBridges),
        bridges -> followed(pipeline, bridges, depth));
  }

  private Answer<List<FailedJob>> followed(
      HostAddress pipeline, List<GitLabPipelineReplies.Bridge> bridges, int depth) {
    List<FailedJob> jobs = new ArrayList<>();
    for (GitLabPipelineReplies.Bridge bridge : bridges) {
      Answer<List<FailedJob>> child = child(pipeline, bridge, depth);
      if (child.facts().isEmpty()) {
        return child;
      }
      jobs.addAll(child.facts().get());
    }
    return found(jobs);
  }

  private Answer<List<FailedJob>> child(
      HostAddress parent, GitLabPipelineReplies.Bridge bridge, int depth) {
    if (!bridge.hasChild() || depth >= DEEPEST_CHILD) {
      return unread(bridge, "child pipeline not followed");
    }
    Answer<List<FailedJob>> read =
        in(new HostAddress(parent.hostname(), bridge.projectId(), bridge.pipelineId()), depth + 1);
    return read.facts().filter(List::isEmpty).isPresent()
        ? unread(bridge, "child pipeline lists no failed job")
        : read;
  }

  private static Answer<List<FailedJob>> unread(GitLabPipelineReplies.Bridge bridge, String why) {
    return Answer.failed(
        TokenUsage.NONE, "failed bridge " + OneLine.clipped(bridge.name()) + ": " + why);
  }

  private static Answer<List<FailedJob>> found(List<FailedJob> jobs) {
    return new Answer<>(Optional.of(jobs), TokenUsage.NONE);
  }

  private FailedJob read(HostAddress address, FailedJob job) {
    if (job.infrastructure() || !SCRIPT_FAILURE.equals(job.reason())) {
      return job;
    }
    Answer<String> trace =
        cli.run(address.hostname(), api(address, "/jobs/" + job.id() + "/trace"));
    return trace.facts().filter(GitLabPipelineReplies::endedBeforeScript).isPresent()
        ? new FailedJob(job.id(), job.name(), job.reason(), true)
        : job;
  }
}
