package dev.jagt.orchestrator.surface.mcp.tools;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.command.master.MasterPresses;
import dev.jagt.orchestrator.flow.capability.TaskAction;
import dev.jagt.orchestrator.flow.role.Point;
import dev.jagt.orchestrator.notify.Notifications;
import dev.jagt.orchestrator.port.channel.Notification;
import dev.jagt.orchestrator.protocol.MessageContext;
import dev.jagt.orchestrator.protocol.Schema;
import dev.jagt.orchestrator.protocol.message.Message;
import dev.jagt.orchestrator.service.AgentSessions;
import dev.jagt.orchestrator.service.CommandService;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.SessionRelay;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.TaskProvisioning;
import dev.jagt.orchestrator.service.TaskRetarget;
import dev.jagt.orchestrator.service.report.AgentStatusReports;
import dev.jagt.orchestrator.service.report.MessageContexts;
import dev.jagt.orchestrator.service.report.OwnStatusReports;
import dev.jagt.orchestrator.service.task.TaskViews;
import dev.jagt.orchestrator.surface.mcp.Audience;
import dev.jagt.orchestrator.surface.mcp.Effect;
import dev.jagt.orchestrator.surface.mcp.McpToolRegistry;
import dev.jagt.orchestrator.surface.mcp.MessageHandler;
import dev.jagt.orchestrator.surface.mcp.MessageTool;
import dev.jagt.orchestrator.surface.mcp.ToolHandler;
import dev.jagt.orchestrator.surface.mcp.refusal.CallerScope;
import dev.jagt.orchestrator.task.repo.ProjectConfig;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;

class McpToolScopeTest {

  @ParameterizedTest
  @ValueSource(strings = {"deploy_task", "revert_task"})
  void refusesSubAgentReachingForTheToolsThatWriteSharedBranch(String tool) {
    CommandService commands = mock(CommandService.class);
    Registered registered = new Registered();
    new DeployTools(commands).declare(registered);
    ToolHandler handler = registered.handlers.get(tool);

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), "ABC-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(tool + " is root-only");
    verifyNoInteractions(commands);
  }

  @Test
  void offersNoToolThatClosesTask() {
    Registered registered = new Registered();
    new TaskLifecycleTools(
            mock(TaskProvisioning.class), mock(TaskViews.class), mock(ConfigService.class))
        .declare(registered);
    Map<String, ToolHandler> tools = registered.handlers;

    assertThat(tools).doesNotContainKey("remove_task");
  }

  @Test
  void letsTheMasterDeployBecauseItRunsInNoWorktree() {
    CommandService commands = mock(CommandService.class);
    Registered registered = new Registered();
    new DeployTools(commands).declare(registered);
    ToolHandler handler = registered.handlers.get("deploy_task");
    when(commands.execute("ABC-1", TaskAction.DEPLOY)).thenReturn("deployed ABC-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), null);

    assertThat(answered).isEqualTo("deployed ABC-1");
  }

  @Test
  void letsTheMasterRevertDeployBecauseItRunsInNoWorktree() {
    CommandService commands = mock(CommandService.class);
    Registered registered = new Registered();
    new DeployTools(commands).declare(registered);
    ToolHandler handler = registered.handlers.get("revert_task");
    when(commands.execute("ABC-1", TaskAction.REVERT)).thenReturn("reverted ABC-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), null);

    assertThat(answered).isEqualTo("reverted ABC-1");
  }

  @Test
  void refusesStatusUpdateAimedAtSiblingTask() {
    StateService stateService = mock(StateService.class);
    AgentStatusReports statusReports = mock(AgentStatusReports.class);
    when(stateService.canonicalTaskId("OTHER-1")).thenReturn("OTHER-1");
    OwnStatusReports ownReports = mock(OwnStatusReports.class);
    Registered registered = new Registered();
    new StatusTools(
            statusReports,
            mock(MessageContexts.class),
            ownReports,
            new CallerScope(stateService),
            mock(Notifications.class))
        .declare(registered);
    ToolHandler handler = registered.handlers.get("update_agent_status");

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper().readTree("{\"status\":\"DONE\",\"taskId\":\"OTHER-1\"}"),
                    "MINE-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("only act on their own task");
    verifyNoInteractions(statusReports, ownReports);
  }

  @Test
  void letsAnAgentReportOnItsOwnTaskWithoutNamingIt() {
    AgentStatusReports statusReports = mock(AgentStatusReports.class);
    OwnStatusReports ownReports = mock(OwnStatusReports.class);
    when(ownReports.contextFor(any())).thenReturn(MessageContext.NONE);
    Registered registered = new Registered();
    new StatusTools(
            statusReports,
            mock(MessageContexts.class),
            ownReports,
            new CallerScope(mock(StateService.class)),
            mock(Notifications.class))
        .declare(registered);
    ToolHandler handler = registered.handlers.get("update_agent_status");
    when(ownReports.report(argThat(said -> "IN_PROGRESS".equals(said.status())), eq("MINE-1")))
        .thenReturn("recorded for MINE-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper()
                    .readTree(
                        "{\"status\":\"IN_PROGRESS\",\"message\":\"working\",\"why\":\"started on"
                            + " the ticket\"}"),
                "MINE-1");

    assertThat(answered).isEqualTo("recorded for MINE-1");
  }

  @Test
  void notifiesTheHumanWithTheTitleAndLineTheCallerGave() {
    Notifications notifications = mock(Notifications.class);
    Registered registered = new Registered();
    new StatusTools(
            mock(AgentStatusReports.class),
            mock(MessageContexts.class),
            mock(OwnStatusReports.class),
            new CallerScope(mock(StateService.class)),
            notifications)
        .declare(registered);
    ToolHandler handler = registered.handlers.get("notify_user");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper().readTree("{\"title\":\"jagt\",\"message\":\"round addressed\"}"),
                "MINE-1");

    verify(notifications)
        .send(Notification.fromAgent(Point.YOUR_MOVE.id(), null, "jagt", "round addressed"));
    assertThat(answered).isEqualTo("Notification sent");
  }

  @Test
  void refusesSubAgentCreatingTask() {
    TaskProvisioning provisioning = mock(TaskProvisioning.class);
    Registered registered = new Registered();
    new TaskLifecycleTools(provisioning, mock(TaskViews.class), mock(ConfigService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers.get("initialize_task");

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper().readTree("{\"taskId\":\"ABC-2\",\"projectKey\":\"demo\"}"),
                    "ABC-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("initialize_task is root-only");
    verifyNoInteractions(provisioning);
  }

  @Test
  void tellsTheMasterWhatEachConfiguredProjectIsAndWhichLabelsPlaceAnItemInIt() {
    ConfigService config = mock(ConfigService.class);
    when(config.load())
        .thenReturn(
            ConfigFile.defaults()
                .withProjects(
                    Map.of(
                        "api",
                        new ProjectConfig(
                            new ProjectConfig.Repository(
                                "/api",
                                List.of("backend"),
                                "the order API",
                                List.of(),
                                null,
                                null,
                                null),
                            new ProjectConfig.Branches("origin/main", "dev", null),
                            ProjectConfig.CodeHost.defaults(),
                            new ProjectConfig.Verify(List.of(), null),
                            ProjectConfig.Setup.NONE))));
    Registered registered = new Registered();
    new TaskLifecycleTools(mock(TaskProvisioning.class), mock(TaskViews.class), config)
        .declare(registered);
    ToolHandler handler = registered.handlers.get("list_projects");

    Object listed = Objects.requireNonNull(handler).call(new JsonMapper().readTree("{}"), null);

    assertThat(listed.toString()).contains("api: the order API — labels [backend]");
  }

  @ParameterizedTest
  @ValueSource(strings = {"write_task_context", "open_task_tab", "close_task_tab", "focus_task"})
  void refusesSubAgentDrivingEvenItsOwnSession(String tool) {
    AgentSessions sessions = mock(AgentSessions.class);
    SessionRelay relay = mock(SessionRelay.class);
    Registered registered = new Registered();
    new SessionTools(sessions, relay, mock(CommandService.class)).declare(registered);
    ToolHandler handler = registered.handlers.get(tool);

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper()
                        .readTree("{\"taskId\":\"MINE-1\",\"instructions\":\"commit and push\"}"),
                    "MINE-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(tool + " is root-only");
    verifyNoInteractions(sessions, relay);
  }

  @ParameterizedTest
  @CsvSource({"diff, DIFF", "project, CODE"})
  void opensAnAgentsOwnTaskInTheEditorThroughTheCommandGate(String mode, TaskAction action) {
    CommandService commands = mock(CommandService.class);
    Registered registered = new Registered();
    new CodeTools(commands, new CallerScope(mock(StateService.class))).declare(registered);
    ToolHandler handler = registered.handlers.get("open_code");
    when(commands.execute("MINE-1", action)).thenReturn("opened MINE-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"mode\":\"" + mode + "\"}"), "MINE-1");

    assertThat(answered).isEqualTo("opened MINE-1");
  }

  @Test
  void refreshesAnAgentsOwnTaskFilesThroughTheCommandGate() {
    CommandService commands = mock(CommandService.class);
    Registered registered = new Registered();
    StateService state = mock(StateService.class);
    when(state.canonicalTaskId("MINE-1")).thenReturn("MINE-1");
    new RefreshTools(commands, new CallerScope(state)).declare(registered);
    ToolHandler handler = registered.handlers.get("refresh_files");
    when(commands.execute("MINE-1", TaskAction.REFRESH)).thenReturn("refresh MINE-1: finished");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"MINE-1\"}"), "MINE-1");

    assertThat(answered).isEqualTo("refresh MINE-1: finished");
  }

  @Test
  void retargetsAnAgentsOwnTaskOntoTheBaseItNamed() {
    TaskRetarget retarget = mock(TaskRetarget.class);
    Registered registered = new Registered();
    new BranchTools(retarget, new CallerScope(mock(StateService.class))).declare(registered);
    ToolHandler handler = registered.handlers.get("retarget_task");
    when(retarget.retarget("MINE-1", "ABC-41")).thenReturn("retargeted MINE-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"branch\":\"ABC-41\"}"), "MINE-1");

    assertThat(answered).isEqualTo("retargeted MINE-1");
  }

  @Test
  void focusesTaskThroughTheCommandGate() {
    AgentSessions sessions = mock(AgentSessions.class);
    CommandService commands = mock(CommandService.class);
    Registered registered = new Registered();
    new SessionTools(sessions, mock(SessionRelay.class), commands).declare(registered);
    ToolHandler handler = registered.handlers.get("focus_task");
    when(commands.execute("ABC-1", TaskAction.FOCUS)).thenReturn("focused ABC-1");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), null);

    assertThat(answered).isEqualTo("focused ABC-1");
    verifyNoInteractions(sessions);
  }

  @Test
  void opensTaskTabInTheModeTheMasterNamed() {
    AgentSessions sessions = mock(AgentSessions.class);
    when(sessions.openTaskTab("ABC-1", "plan")).thenReturn("tab open for ABC-1");
    Registered registered = new Registered();
    new SessionTools(sessions, mock(SessionRelay.class), mock(CommandService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers.get("open_task_tab");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\",\"mode\":\"plan\"}"), null);

    assertThat(answered).isEqualTo("tab open for ABC-1");
  }

  @Test
  void closesTaskTabForTheMaster() {
    AgentSessions sessions = mock(AgentSessions.class);
    when(sessions.closeTaskTab("ABC-1")).thenReturn("tab closed for ABC-1");
    Registered registered = new Registered();
    new SessionTools(sessions, mock(SessionRelay.class), mock(CommandService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers.get("close_task_tab");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"taskId\":\"ABC-1\"}"), null);

    assertThat(answered).isEqualTo("tab closed for ABC-1");
  }

  @Test
  void writesTheInstructionsTheMasterGaveToTheTasksContext() {
    SessionRelay relay = mock(SessionRelay.class);
    when(relay.writeTaskContext("ABC-1", "commit and push"))
        .thenReturn("context written for ABC-1");
    Registered registered = new Registered();
    new SessionTools(mock(AgentSessions.class), relay, mock(CommandService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers.get("write_task_context");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper()
                    .readTree("{\"taskId\":\"ABC-1\",\"instructions\":\"commit and push\"}"),
                null);

    assertThat(answered).isEqualTo("context written for ABC-1");
  }

  @Test
  void listsEveryTaskForTheMaster() {
    TaskViews taskViews = mock(TaskViews.class);
    when(taskViews.listing()).thenReturn("ABC-1 IN_PROGRESS");
    Registered registered = new Registered();
    new TaskLifecycleTools(mock(TaskProvisioning.class), taskViews, mock(ConfigService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers.get("list_tasks");

    String answered = Objects.requireNonNull(handler).call(new JsonMapper().readTree("{}"), null);

    assertThat(answered).isEqualTo("ABC-1 IN_PROGRESS");
  }

  @Test
  void initializesTaskForTheMasterAndAnswersWhatProvisioningSaid() {
    TaskProvisioning provisioning = mock(TaskProvisioning.class);
    when(provisioning.initializeTask(any())).thenReturn("ABC-2 initialized");
    Registered registered = new Registered();
    new TaskLifecycleTools(provisioning, mock(TaskViews.class), mock(ConfigService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers.get("initialize_task");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper()
                    .readTree(
                        "{\"taskId\":\"ABC-2\",\"projectKey\":\"demo\",\"why\":\"user asked for"
                            + " ABC-2\"}"),
                null);

    assertThat(answered).isEqualTo("ABC-2 initialized");
  }

  @Test
  void refusesSubAgentListingEveryTask() {
    TaskViews taskViews = mock(TaskViews.class);
    Registered registered = new Registered();
    new TaskLifecycleTools(mock(TaskProvisioning.class), taskViews, mock(ConfigService.class))
        .declare(registered);
    ToolHandler handler = registered.handlers.get("list_tasks");

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(new JsonMapper().readTree("{\"taskId\":\"MINE-1\"}"), "MINE-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("list_tasks is root-only");
    verifyNoInteractions(taskViews);
  }

  @ParameterizedTest
  @ValueSource(strings = {"press_task", "run_command"})
  void refusesSubAgentPressingVerbOrCommand(String tool) {
    MasterPresses presses = mock(MasterPresses.class);
    Registered registered = new Registered();
    new PressTools(presses).declare(registered);
    ToolHandler handler = registered.handlers.get(tool);

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper().readTree("{\"taskId\":\"ABC-1\",\"verb\":\"done\"}"),
                    "MINE-1"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining(tool + " is root-only");
    verifyNoInteractions(presses);
  }

  @Test
  void letsTheMasterPressVerbOnTaskWithTheProjectItNames() {
    MasterPresses presses = mock(MasterPresses.class);
    when(presses.press("ABC-1", "remove-repo", "api", null)).thenReturn("removed api from ABC-1");
    Registered registered = new Registered();
    new PressTools(presses).declare(registered);
    ToolHandler handler = registered.handlers.get("press_task");

    String answered =
        Objects.requireNonNull(handler)
            .call(
                new JsonMapper()
                    .readTree(
                        "{\"taskId\":\"ABC-1\",\"verb\":\"remove-repo\",\"project\":\"api\"}"),
                null);

    assertThat(answered).isEqualTo("removed api from ABC-1");
  }

  @Test
  void refusesVerbNoTaskActionNames() {
    MasterPresses presses = mock(MasterPresses.class);
    Registered registered = new Registered();
    new PressTools(presses).declare(registered);
    ToolHandler handler = registered.handlers.get("press_task");

    assertThatThrownBy(() ->
            Objects.requireNonNull(handler)
                .call(
                    new JsonMapper().readTree("{\"taskId\":\"ABC-1\",\"verb\":\"explode\"}"), null))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(presses);
  }

  @Test
  void letsTheMasterRunCommandNoTaskOwns() {
    MasterPresses presses = mock(MasterPresses.class);
    when(presses.run("stats", "today")).thenReturn("spent 3");
    Registered registered = new Registered();
    new PressTools(presses).declare(registered);
    ToolHandler handler = registered.handlers.get("run_command");

    String answered =
        Objects.requireNonNull(handler)
            .call(new JsonMapper().readTree("{\"verb\":\"stats\",\"tail\":\"today\"}"), null);

    assertThat(answered).isEqualTo("spent 3");
  }

  private static final class Registered implements McpToolRegistry {

    private final Map<String, ToolHandler> handlers = new HashMap<>();

    @Override
    public <T extends Message> void tool(
        String name,
        Audience audience,
        Effect effect,
        Schema schema,
        Class<T> message,
        BiFunction<T, @Nullable String, MessageContext> context,
        MessageHandler<T> handler) {
      handlers.put(
          name, MessageTool.of(new JsonMapper(), name, audience, message, context, handler));
    }
  }
}
