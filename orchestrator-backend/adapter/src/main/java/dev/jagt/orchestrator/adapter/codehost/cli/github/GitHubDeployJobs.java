package dev.jagt.orchestrator.adapter.codehost.cli.github;

import dev.jagt.orchestrator.adapter.codehost.cli.HostAddress;
import dev.jagt.orchestrator.adapter.codehost.cli.HostAnswers;
import dev.jagt.orchestrator.adapter.codehost.cli.HostCli;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CommitPipeline;
import dev.jagt.orchestrator.port.codehost.DeployJob;
import dev.jagt.orchestrator.task.observe.JobName;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.StreamSupport;
import lombok.RequiredArgsConstructor;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The green deploy job of a workflow run on a commit holding a sha, and the one read of whether a
 * commit holds another.
 */
@RequiredArgsConstructor
final class GitHubDeployJobs {

  private static final String NEWEST = "30";
  private static final String SUCCESS = "success";
  private static final String DEPLOY = "deploy";
  private static final Set<String> AHEAD = Set.of("ahead", "identical");
  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final HostCli cli;

  static Answer<String> compared(HostCli cli, HostAddress address, String base, String head) {
    return cli.run(
        address.hostname(),
        List.of(
            "api",
            "--hostname",
            address.hostname(),
            "repos/" + address.project() + "/compare/" + base + "..." + head,
            "--jq",
            ".status"));
  }

  static boolean ahead(String status) {
    return AHEAD.contains(status.strip());
  }

  /** {@code project}'s id is the sha the run's commit must hold. */
  Answer<DeployJob> on(HostAddress project) {
    return HostAnswers.then(
        cli.parsed(
            cli.run(
                project.hostname(),
                List.of(
                    "run",
                    "list",
                    "--status",
                    SUCCESS,
                    "--json",
                    "databaseId,headSha,url",
                    "--limit",
                    NEWEST,
                    "-R",
                    project.repository())),
            GitHubDeployJobs::runs),
        runs -> HostAnswers.firstFound(runs, run -> hit(project, run)));
  }

  private Answer<Optional<DeployJob>> hit(HostAddress project, Run run) {
    return HostAnswers.then(
        holds(project, run),
        held ->
            held
                ? jobOf(project, run)
                : new Answer<>(
                    Optional.<Optional<DeployJob>>of(Optional.empty()), TokenUsage.NONE));
  }

  private Answer<Boolean> holds(HostAddress project, Run run) {
    if (run.sha().startsWith(project.id())) {
      return new Answer<>(Optional.of(true), TokenUsage.NONE);
    }
    return cli.parsed(compared(cli, project, project.id(), run.sha()), GitHubDeployJobs::ahead);
  }

  private Answer<Optional<DeployJob>> jobOf(HostAddress project, Run run) {
    return cli.parsed(
        cli.run(
            project.hostname(),
            List.of("run", "view", run.id(), "--json", "jobs", "-R", project.repository())),
        output -> deployJob(output, run));
  }

  private static List<Run> runs(String output) {
    return StreamSupport.stream(JSON.readTree(output).spliterator(), false)
        .map(run ->
            new Run(
                run.path("databaseId").asString(""),
                run.path("headSha").asString(""),
                run.path("url").asString("")))
        .toList();
  }

  private static Optional<DeployJob> deployJob(String output, Run run) {
    return StreamSupport.stream(JSON.readTree(output).path("jobs").spliterator(), false)
        .filter(GitHubDeployJobs::greenDeploy)
        .findFirst()
        .map(job ->
            new DeployJob(
                new JobName(job.path("name").asString("")),
                job.path("databaseId").asLong(0),
                new CommitPipeline(SUCCESS, run.url()),
                run.sha()));
  }

  private static boolean greenDeploy(JsonNode job) {
    return SUCCESS.equals(job.path("conclusion").asString(""))
        && job.path("name").asString("").toLowerCase(Locale.ROOT).contains(DEPLOY);
  }

  private record Run(String id, String sha, String url) {}
}
