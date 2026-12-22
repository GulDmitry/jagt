package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestNewTaskBuilder.newTask;
import static dev.jagt.orchestrator.e2e.TestReviewFactsBuilder.reviewFacts;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.adapter.tmux.TmuxProperties;
import dev.jagt.orchestrator.config.path.OrchestratorPaths;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TaskProvisioning;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.service.stop.TaskStops;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.task.launch.NewTask;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import lombok.Getter;
import org.springframework.context.ApplicationContext;

@Getter
public final class ReviewWorldModel {

  static final String TASK = "ABC-1";
  static final String TITLE = "Widget layout is off";

  private final TaskProvisioning provisioning;
  private final StateService stateService;
  private final TaskStops stops;
  private final TaskViews views;
  private final OrchestratorPaths paths;
  private final TmuxProperties properties;
  private final FlowHarness flow;

  ReviewWorldModel(ApplicationContext context, Path workspace, int port) {
    provisioning = context.getBean(TaskProvisioning.class);
    stateService = context.getBean(StateService.class);
    stops = context.getBean(TaskStops.class);
    views = context.getBean(TaskViews.class);
    paths = context.getBean(OrchestratorPaths.class);
    properties = context.getBean(TmuxProperties.class);
    flow = FlowHarness.forTask(context, workspace, TASK, port);
  }

  void writesOneProject() throws IOException {
    ConfigWorldModel.writeConfig(paths.configFile(), flow.paths().repo(), "shared", false);
  }

  void leavesNothingBehind() {
    stateService.removeTask(TASK);
    RepositoryWorldModel.forgetTask(flow.paths().repo(), flow.paths().worktree(), TASK);
    RepositoryWorldModel.forgetTask(flow.paths().webRepo(), flow.paths().webWorktree(), TASK);
    RepositoryWorldModel.resetDeployBranch(flow.paths().repo());
    RepositoryWorldModel.resetDeployBranch(flow.paths().webRepo());
    TmuxWorldModel.killTmuxSessions(Objects.requireNonNull(properties.command()));
  }

  void theTaskSpansBothRepositories(Assistants assistants)
      throws IOException, InterruptedException {
    ConfigWorldModel.writeConfig(
        paths.configFile(),
        new LinkedHashMap<>(Map.of("proj", flow.paths().repo(), "web", flow.paths().webRepo())),
        "shared",
        false);
    provisioning.initializeTask(
        newTask()
            .withTask(TASK)
            .withProjects(List.of("proj", "web"))
            .withInstructions("Move both sides of the contract")
            .build());
    Files.writeString(flow.paths().worktree().resolve("widget.txt"), "api side\n");
    Files.writeString(flow.paths().webWorktree().resolve("widget.txt"), "web side\n");
    when(assistants.codeHost().readReview(flow.paths().request()))
        .thenReturn(
            new Answer<>(Optional.of(reviewFacts().withApproved(true).build()), TokenUsage.NONE));
    when(assistants.codeHost().readReview(flow.paths().webRequest()))
        .thenReturn(
            new Answer<>(Optional.of(reviewFacts().withApproved(true).build()), TokenUsage.NONE));
  }

  String theAgentHandsBackAndThePushedRoundOpensItsRequest()
      throws IOException, InterruptedException {
    writesOneProject();
    provisioning.initializeTask(
        NewTask.builder(TASK, "proj")
            .instructions("Fix the widget")
            .title(TITLE)
            .ticketUrl("https://tracker.example/" + TASK)
            .build());
    Files.writeString(flow.paths().worktree().resolve("widget.txt"), "fixed\n");
    Files.writeString(flow.paths().worktree().resolve("task_notes.md"), "widget fixed\n");
    flow.agent().agentReports("REVIEW_PENDING", "widget fixed", "");
    String shipped = flow.agent().act("ship");
    flow.agent().agentCommitsAndPushes(flow.paths().worktree(), TASK + " " + TITLE);
    flow.agent()
        .agentReports(
            "CI_POLLING",
            "review request: " + flow.paths().request(),
            ", \"reviewRequestUrl\": \"" + flow.paths().request() + "\"");
    return shipped;
  }

  void bothSidesPushedAndRequestsReported() throws IOException, InterruptedException {
    flow.agent().agentCommitsAndPushes(flow.paths().worktree(), TASK + " " + TITLE);
    flow.agent().agentCommitsAndPushes(flow.paths().webWorktree(), TASK + " " + TITLE);
    flow.agent()
        .agentReports(
            "CI_POLLING",
            "requests up",
            ", \"reviewRequests\": {\"proj\": \""
                + flow.paths().request()
                + "\", \"web\": \""
                + flow.paths().webRequest()
                + "\"}");
  }

  void theHostReadsThreads(CodeHost codeHost, List<String> threads) {
    doReturn(new Answer<>(Optional.of(OpenThreads.of(List.of(), threads, "")), TokenUsage.NONE))
        .when(codeHost)
        .openThreads(any(), eq(flow.paths().request()));
  }

  void theTrackerKnowsTheTicket(Assistants assistants) {
    when(assistants.tracker().readTicket(eq(TASK), any()))
        .thenReturn(
            new Answer<>(
                Optional.of(
                    TicketFacts.defaults()
                        .withExists(true)
                        .withKey(TASK)
                        .withTitle(TITLE)
                        .withTrackerProject("ABC")
                        .withUrl("https://tracker.example.com/" + TASK)),
                TokenUsage.NONE));
  }
}
