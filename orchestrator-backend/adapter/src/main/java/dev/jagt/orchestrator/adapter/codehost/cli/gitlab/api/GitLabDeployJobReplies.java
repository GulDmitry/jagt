package dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api;

import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.task.observe.JobName;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.StreamSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code glab} prints of the pipelines and jobs that may hold a deploy. */
final class GitLabDeployJobReplies {

  private static final String SUCCESS = "success";
  private static final String DEPLOY = "deploy";
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private GitLabDeployJobReplies() {}

  static List<Pipeline> pipelines(String output) {
    return StreamSupport.stream(JSON.readTree(output).spliterator(), false)
        .map(GitLabDeployJobReplies::pipelineOf)
        .toList();
  }

  private static Pipeline pipelineOf(JsonNode pipeline) {
    return new Pipeline(pipeline.path("id").asString(""), pipeline.path("sha").asString(""));
  }

  static Optional<DeployJob> deployJob(String output, String commit) {
    return StreamSupport.stream(JSON.readTree(output).spliterator(), false)
        .filter(GitLabDeployJobReplies::greenDeploy)
        .findFirst()
        .map(job -> deployJobOf(job, commit));
  }

  private static boolean greenDeploy(JsonNode job) {
    return SUCCESS.equals(job.path("status").asString(""))
        && job.path("name").asString("").toLowerCase(Locale.ROOT).contains(DEPLOY);
  }

  private static DeployJob deployJobOf(JsonNode job, String commit) {
    return new DeployJob(
        new JobName(job.path("name").asString("")),
        job.path("id").asLong(0),
        new CommitPipeline(SUCCESS, job.path("pipeline").path("web_url").asString("")),
        commit);
  }

  record Pipeline(String id, String sha) {}
}
