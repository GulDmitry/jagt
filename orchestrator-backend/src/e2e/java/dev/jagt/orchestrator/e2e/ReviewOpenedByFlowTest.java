package dev.jagt.orchestrator.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.surface.mcp.refusal.MasterToken;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import dev.jagt.orchestrator.task.turn.StatusChange;
import java.io.IOException;
import java.nio.file.Files;
import java.time.Clock;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = Clock.class)
final class ReviewOpenedByFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final ReviewWorldModel world;

  @Autowired
  ReviewOpenedByFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new ReviewWorldModel(context, workspace(context), port);
  }

  @BeforeEach
  void oneProject() throws IOException {
    world.writesOneProject();
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @Test
  void taskOpenedOnTheBoardRecordsTheBoardAsItsOpener() throws Exception {
    FlowHarness flow = world.getFlow();
    world.theTrackerKnowsTheTicket(assistants);

    flow.agent()
        .post(
            "/api/tasks",
            "{\"ref\": \"" + ReviewWorldModel.TASK + "\", \"project\": \"proj\"}",
            Map.of());

    assertThat(flow.awaits().task().standing().history())
        .extracting(StatusChange::status, StatusChange::origin)
        .containsExactly(tuple(TaskStatus.NEW, ActionOrigin.BOARD));
  }

  @Test
  void taskOpenedByTheRootSessionRecordsTheRootAsItsOpener() throws Exception {
    FlowHarness flow = world.getFlow();
    String call =
        """
        {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
         "params": {"name": "initialize_task", "arguments": {"taskId": "%s", "projectKey": "proj", "why": "user asked for it"}}}\
        """
            .formatted(ReviewWorldModel.TASK);

    flow.agent()
        .post(
            "/mcp",
            call,
            Map.of(
                MasterToken.HEADER,
                Files.readString(world.getPaths().markerPaths().token()).strip()));

    assertThat(flow.awaits().task().standing().history())
        .extracting(StatusChange::status, StatusChange::origin)
        .containsExactly(tuple(TaskStatus.NEW, ActionOrigin.ROOT));
  }
}
