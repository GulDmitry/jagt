package dev.jagt.orchestrator.e2e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Answers.RETURNS_DEEP_STUBS;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.TaskStatus;
import java.io.IOException;
import java.time.Clock;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@E2eFlow.OnPort
@MockitoSpyBean(types = {Clock.class, CodeHost.class})
final class MasterDeployFlowTest extends FlowWorldModel {

  @MockitoBean(answers = RETURNS_DEEP_STUBS)
  private Assistants assistants;

  private final MasterWorldModel world;

  @Autowired
  MasterDeployFlowTest(ApplicationContext context, @LocalServerPort int port) {
    super();
    world = new MasterWorldModel(context, workspace(context), port);
  }

  @BeforeEach
  void theMasterShippedTheRoundAndItsRequestIsUp() throws IOException, InterruptedException {
    world.theMasterShippedTheRoundAndItsRequestIsUp();
  }

  @AfterEach
  void leaveNothingBehindForTheNextFlow() {
    world.leavesNothingBehind();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("dev.jagt.orchestrator.e2e.MasterModeCase#deploys")
  void deploysGreenRequestAsTheModeAllows(MasterModeCase master) throws Exception {
    FlowHarness flow = world.getFlow();
    world.configuredFor(master);

    flow.agent().act("sweep");
    flow.awaits().awaitRun("reconcile");
    flow.awaits().awaitRun("master-deploy");

    assertThat(
            flow.awaits()
                .awaitTask(task -> task.standing().status() == master.expected())
                .standing()
                .status())
        .isEqualTo(master.expected());
  }

  @Test
  void asksTheSessionToCheckTheDeployOnceItsPipelineIsGreen() throws Exception {
    FlowHarness flow = world.getFlow();
    flow.agent().act("sweep");
    flow.awaits().awaitRun("reconcile");
    flow.awaits().awaitRun("master-deploy");
    flow.awaits().awaitTask(task -> task.standing().status() == TaskStatus.DEPLOYED);
    String deployed =
        RepositoryWorldModel.git(flow.paths().origin(), "rev-parse", "dev").substring(0, 8);

    flow.awaits().awaitRun("deploy-check");

    flow.awaits().awaitTold("Make sure it is deployed and works");
    assertThat(flow.awaits().taskContext())
        .contains(MasterWorldModel.TASK + " is deployed:\n- proj: " + deployed + " on dev");
  }
}
