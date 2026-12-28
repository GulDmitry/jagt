package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestJudgementBuilder.judgement;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

import dev.jagt.orchestrator.port.agent.role.AgentFiles;
import dev.jagt.orchestrator.port.assistant.RoundReviewer.Finding;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = {Clock.class, CodeHost.class})
final class MasterConflictFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final MasterWorldModel world;

  @Autowired
  MasterConflictFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new MasterWorldModel(context, workspace(context), port);
  }

  @BeforeEach
  void theSessionWasHandedTheConflict() throws IOException, InterruptedException {
    world.theSessionWasHandedTheConflict();
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @Test
  void handsDeployConflictToTheSessionAndFinishesTheDeployOnceItIsResolved() throws Exception {
    FlowHarness flow = world.getFlow();
    Path resolveIn = flow.paths().worktree().resolveSibling("proj-deploy");
    assertThat(Files.readString(flow.paths().worktree().resolve(AgentFiles.KNOWLEDGE_FILE)).lines())
        .anySatisfy(line -> assertThat(line).contains("Also yours", resolveIn.toString()));
    Files.writeString(resolveIn.resolve("widget.txt"), "both sides, resolved\n");
    RepositoryWorldModel.git(resolveIn, "add", "widget.txt");
    flow.awaits().awaitRun("deploy-conflict");

    assertThat(
            flow.awaits()
                .awaitTask(task -> task.standing().status() == TaskStatus.DEPLOYED)
                .standing()
                .status())
        .isEqualTo(TaskStatus.DEPLOYED);
    assertThat(RepositoryWorldModel.git(flow.paths().origin(), "log", "-1", "--format=%s", "dev"))
        .contains("Merge branch '" + MasterWorldModel.TASK + "' into dev");
  }

  @Test
  void answersQuestionAtDeployConflictUnderTheHandOffItLeavesStanding() throws Exception {
    FlowHarness flow = world.getFlow();
    flow.reviewer()
        .judges(
            judgement()
                .withFindings(
                    List.of(new Finding("", "keep both lines", "decided", "unguarded", "", "")))
                .build());

    flow.agent()
        .mcp(
            """
            {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
             "params": {"name": "update_agent_status",
                        "arguments": {"status": "IN_PROGRESS", "message": "keep both lines?", "why": "a conflict needs a call",
                                      "outcome": "question"}}}\
            """);
    flow.awaits().awaitRun("master-answer");

    flow.awaits().awaitTold("keep both lines");
    assertThat(flow.awaits().taskContext()).contains("did not deploy");
    assertThat(flow.awaits().task().standing().status()).isEqualTo(TaskStatus.DEPLOY_CONFLICT);
  }
}
