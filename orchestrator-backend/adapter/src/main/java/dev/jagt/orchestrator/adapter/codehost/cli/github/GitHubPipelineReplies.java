package dev.jagt.orchestrator.adapter.codehost.cli.github;

import dev.jagt.orchestrator.adapter.codehost.cli.BranchTip;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code gh} prints of a pipeline, read as jagt's own words. */
final class GitHubPipelineReplies {

  private static final String STARTUP_FAILURE = "startup_failure";
  private static final Set<String> RAN_FINE = Set.of("success", "skipped", "neutral");
  private static final Set<String> FAILED =
      Set.of("failure", "startup_failure", "cancelled", "timed_out", "action_required");
  private static final Set<String> RUNNING =
      Set.of("queued", "in_progress", "waiting", "requested", "pending");
  private static final CommitPipeline NO_PIPELINE = new CommitPipeline("none", "");
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private GitHubPipelineReplies() {}

  static BranchTip newest(String output) {
    JsonNode runs = JSON.readTree(output);
    String head = runs.path(0).path("headSha").asString("");
    return new BranchTip(head, worst(runs, run -> run.path("headSha").asString("").equals(head)));
  }

  static CommitPipeline pipeline(String output) {
    return worst(JSON.readTree(output), _ -> true);
  }

  static List<FailedJob> jobs(HostAddress address, String output) {
    JsonNode run = JSON.readTree(output);
    if (STARTUP_FAILURE.equals(run.path("conclusion").asString(""))) {
      return List.of(new FailedJob(address.id(), "workflow", STARTUP_FAILURE, true));
    }
    List<FailedJob> jobs = new ArrayList<>();
    run.path("jobs").forEach(job -> addFailed(jobs, job));
    return jobs;
  }

  private static CommitPipeline pipelineOf(JsonNode run) {
    String status = run.path("status").asString("");
    String said = "completed".equals(status) ? run.path("conclusion").asString("") : status;
    return new CommitPipeline(verdict(said), run.path("url").asString(""));
  }

  private static CommitPipeline worst(JsonNode runs, Predicate<JsonNode> counted) {
    CommitPipeline worst = NO_PIPELINE;
    for (JsonNode run : runs) {
      if (!counted.test(run)) {
        continue;
      }
      CommitPipeline read = pipelineOf(run);
      if (worst.equals(NO_PIPELINE)
          || Pipeline.of(read.status()).severity() < Pipeline.of(worst.status()).severity()) {
        worst = read;
      }
    }
    return worst;
  }

  private static String verdict(String said) {
    if (RAN_FINE.contains(said)) {
      return "success";
    }
    if (FAILED.contains(said)) {
      return "failed";
    }
    return RUNNING.contains(said) ? "running" : "unknown";
  }

  private static void addFailed(List<FailedJob> jobs, JsonNode job) {
    String conclusion = job.path("conclusion").asString("");
    if (!conclusion.isBlank() && !RAN_FINE.contains(conclusion)) {
      jobs.add(
          new FailedJob(
              job.path("databaseId").asString(""),
              job.path("name").asString(""),
              conclusion,
              false));
    }
  }
}
