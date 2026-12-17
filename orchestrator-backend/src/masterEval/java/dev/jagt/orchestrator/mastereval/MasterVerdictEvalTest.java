package dev.jagt.orchestrator.mastereval;

import static org.assertj.core.api.Assertions.assertThatCode;

import dev.jagt.orchestrator.eval.EvalPorts;
import dev.jagt.orchestrator.eval.MasterCase;
import dev.jagt.orchestrator.eval.MasterCases;
import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.service.master.PanelAnswer;
import dev.jagt.orchestrator.surface.agent.ReadGateController;
import java.io.IOException;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestInstanceFactoryContext;
import org.junit.jupiter.api.extension.TestInstancePreConstructCallback;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@Tag("masterEval")
@ExtendWith(MasterVerdictEvalTest.ClaimsItsShard.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
    properties = {
      "spring.config.import=",
      "orchestrator.startup-checks=false",
      "orchestrator.terminal=none"
    })
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Import({
  MasterRoundWorldModel.class,
  MasterVerdictRunWorldModel.class,
  MasterDecisionRunWorldModel.class
})
@MockitoSpyBean(types = {ReadGateController.class, PanelAnswer.class})
abstract class MasterVerdictEvalTest implements Supplier<MasterRoundWorldModel> {

  @MockitoBean private UserNotifier userNotifier;

  private static final int DEAD_PORT = EvalPorts.free();
  private static final int GATE_PORT = EvalPorts.free();

  @Override
  public abstract MasterRoundWorldModel get();

  @DynamicPropertySource
  static void orchestratorLivesInTheTrustedEvalRoot(DynamicPropertyRegistry registry)
      throws IOException {
    MasterEvalWorkspace.registerTrustedRoot(registry, GATE_PORT, DEAD_PORT);
  }

  @BeforeAll
  static void nothingLiveIsWithinReach() {
    MasterEvalWorkspace.refuseIfSomethingAnswers(DEAD_PORT);
  }

  @AfterAll
  void turnsOffTheJobStillTickingInTheUnclosedContext() throws IOException, InterruptedException {
    get().reportSpend();
    try {
      MasterEvalFilesWorldModel.writeConfig(
          MasterEvalWorkspace.root().resolve("jagt.yml"),
          MasterEvalWorkspace.root().resolve("placeholder"),
          "roles/master/brief.md",
          "off");
    } finally {
      MasterEvalWorkspace.release();
    }
  }

  @ParameterizedTest(allowZeroInvocations = true)
  @MethodSource("rounds")
  void handsBackTheVerdictHumanWouldHave(MasterCase round) {
    assertThatCode(() -> get().holds(round)).doesNotThrowAnyException();
  }

  static List<MasterCase> rounds() {
    List<MasterCase> matrix = MasterCases.all();
    return IntStream.range(0, matrix.size())
        .filter(index -> index % MasterEvalWorkspace.shards() == MasterEvalWorkspace.shard())
        .mapToObj(matrix::get)
        .toList();
  }

  static final class ClaimsItsShard implements TestInstancePreConstructCallback {
    @Override
    public void preConstructTestInstance(
        TestInstanceFactoryContext factory, ExtensionContext context)
        throws IOException, InterruptedException {
      MasterEvalWorkspace.claim(factory.getTestClass());
    }
  }
}
