package dev.jagt.orchestrator.acceptanceeval;

import static org.assertj.core.api.Assertions.assertThatCode;

import dev.jagt.orchestrator.eval.AcceptanceCase;
import dev.jagt.orchestrator.eval.AcceptanceCases;
import dev.jagt.orchestrator.eval.EvalPorts;
import dev.jagt.orchestrator.port.channel.UserNotifier;
import java.io.IOException;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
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

@Tag("acceptanceEval")
@ExtendWith(AcceptanceVerdictEvalTest.ClaimsItsShard.class)
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
    properties = {
      "spring.config.import=",
      "orchestrator.startup-checks=false",
      "orchestrator.terminal=none"
    })
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@Import({AcceptanceRoundWorldModel.class, AcceptanceJudgingWorldModel.class})
abstract class AcceptanceVerdictEvalTest implements Supplier<AcceptanceRoundWorldModel> {

  @MockitoBean private UserNotifier userNotifier;

  private static final int DEAD_PORT = EvalPorts.free();
  private static final int GATE_PORT = EvalPorts.free();

  @Override
  public abstract AcceptanceRoundWorldModel get();

  @DynamicPropertySource
  static void orchestratorLivesInTheTrustedEvalRoot(DynamicPropertyRegistry registry)
      throws IOException {
    AcceptanceEvalWorkspace.registerTrustedRoot(registry, GATE_PORT, DEAD_PORT);
  }

  @AfterAll
  void reportsWhatTheShardScored() throws IOException {
    get().reportScore();
    AcceptanceEvalWorkspace.release();
  }

  @ParameterizedTest(allowZeroInvocations = true)
  @MethodSource("cases")
  void judgesTheDeployAsHumanWouldHave(AcceptanceCase deployed) {
    assertThatCode(() -> get().holds(deployed)).doesNotThrowAnyException();
  }

  static List<AcceptanceCase> cases() {
    List<AcceptanceCase> all = AcceptanceCases.all();
    return IntStream.range(0, all.size())
        .filter(
            index -> index % AcceptanceEvalWorkspace.shards() == AcceptanceEvalWorkspace.shard())
        .mapToObj(all::get)
        .toList();
  }

  static final class ClaimsItsShard implements TestInstancePreConstructCallback {
    @Override
    public void preConstructTestInstance(
        TestInstanceFactoryContext factory, ExtensionContext context) {
      AcceptanceEvalWorkspace.claim(factory.getTestClass());
    }
  }
}
