package dev.jagt.orchestrator.adapter.codehost.cli.gitlab.api;

import dev.jagt.orchestrator.adapter.codehost.cli.BranchTip;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.task.deploy.FailedJob;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** What {@code glab} prints of a pipeline, read as jagt's own words. */
public final class GitLabPipelineReplies {

  private static final String SUCCESS = "success";
  private static final Set<String> FAILED = Set.of("failed", "canceled", "canceling");
  private static final Set<String> RUNNING =
      Set.of("created", "waiting_for_resource", "preparing", "pending", "running", "scheduled");
  private static final Set<String> INFRASTRUCTURE =
      Set.of(
          "runner_system_failure",
          "stuck_or_timeout_failure",
          "api_failure",
          "scheduler_failure",
          "data_integrity_failure",
          "server_timeout_running",
          "job_execution_server_timeout",
          "missing_dependency_failure");
  private static final String EXPIRED_ARTIFACTS = "missing_dependency_failure";
  private static final Pattern REQUEST_REF = Pattern.compile("refs/merge-requests/(\\d+)/head");
  private static final CommitPipeline NO_PIPELINE = new CommitPipeline("none", "");
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private static final Pattern SECTION = Pattern.compile("section_start:\\d+:(\\w+)");
  private static final String SCRIPT = "step_script";
  private static final Set<String> BEFORE_SCRIPT =
      Set.of("prepare_executor", "prepare_script", "get_sources", "restore_cache");

  private GitLabPipelineReplies() {}

  public static boolean endedBeforeScript(String trace) {
    Set<String> opened =
        SECTION
            .matcher(trace)
            .results()
            .map(section -> section.group(1))
            .collect(Collectors.toSet());
    return !opened.contains(SCRIPT) && opened.stream().anyMatch(BEFORE_SCRIPT::contains);
  }

  public static CommitPipeline pipeline(String output) {
    JsonNode newest = JSON.readTree(output).path(0);
    return newest.isMissingNode()
        ? NO_PIPELINE
        : new CommitPipeline(
            verdict(newest.path("status").asString("")), newest.path("web_url").asString(""));
  }

  public static BranchTip newest(String output) {
    return new BranchTip(JSON.readTree(output).path(0).path("sha").asString(""), pipeline(output));
  }

  public static boolean mergeBaseIs(String output, String sha) {
    return JSON.readTree(output).path("id").asString("").startsWith(sha);
  }

  public static List<FailedJob> jobs(String output) {
    List<FailedJob> jobs = new ArrayList<>();
    JSON.readTree(output)
        .forEach(job -> {
          String reason = job.path("failure_reason").asString("");
          jobs.add(
              new FailedJob(
                  job.path("id").asString(""),
                  job.path("name").asString(""),
                  reason,
                  INFRASTRUCTURE.contains(reason)));
        });
    return jobs;
  }

  public static Optional<String> requestWithExpiredArtifacts(String output) {
    for (JsonNode job : JSON.readTree(output)) {
      Matcher ref = REQUEST_REF.matcher(job.path("ref").asString(""));
      if (EXPIRED_ARTIFACTS.equals(job.path("failure_reason").asString("")) && ref.matches()) {
        return Optional.of(ref.group(1));
      }
    }
    return Optional.empty();
  }

  public static List<Bridge> succeededBridges(String output) {
    return bridges(output, Set.of(SUCCESS));
  }

  public static List<Bridge> failedBridges(String output) {
    return bridges(output, FAILED);
  }

  private static List<Bridge> bridges(String output, Set<String> statuses) {
    List<Bridge> bridges = new ArrayList<>();
    JSON.readTree(output)
        .forEach(bridge -> {
          if (statuses.contains(bridge.path("status").asString(""))) {
            JsonNode child = bridge.path("downstream_pipeline");
            bridges.add(
                new Bridge(
                    bridge.path("name").asString(""),
                    child.path("id").asString(""),
                    child.path("project_id").asString("")));
          }
        });
    return bridges;
  }

  private static String verdict(String said) {
    if (SUCCESS.equals(said)) {
      return SUCCESS;
    }
    if (FAILED.contains(said)) {
      return "failed";
    }
    return RUNNING.contains(said) ? "running" : "unknown";
  }

  public record Bridge(String name, String pipelineId, String projectId) {

    public boolean hasChild() {
      return !pipelineId.isBlank() && !projectId.isBlank();
    }
  }
}
