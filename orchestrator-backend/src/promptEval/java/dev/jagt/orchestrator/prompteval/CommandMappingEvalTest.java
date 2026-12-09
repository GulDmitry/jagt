package dev.jagt.orchestrator.prompteval;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.eval.EvalPorts;
import dev.jagt.orchestrator.eval.EvalQuorum;
import dev.jagt.orchestrator.eval.EvalStalled;
import dev.jagt.orchestrator.eval.ShippedRoot;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.port.assistant.CommandAssistant;
import dev.jagt.orchestrator.port.assistant.CommandAssistant.CommandProposal;
import dev.jagt.orchestrator.port.channel.UserNotifier;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.surface.board.task.PaletteContext;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.deploy.Deployment;
import java.nio.file.Path;
import java.util.List;
import java.util.OptionalDouble;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@Tag("promptEval")
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
    properties = {
      "spring.config.import=",
      "orchestrator.startup-checks=false",
      "orchestrator.terminal=none"
    })
class CommandMappingEvalTest {

  @MockitoBean private UserNotifier userNotifier;

  @TempDir private static Path workspace;

  private final StateService stateService;
  private final PaletteContext board;
  private final CommandAssistant assistant;

  @DynamicPropertySource
  static void orchestratorLivesInTheTempWorkspace(DynamicPropertyRegistry registry)
      throws Exception {
    int port = EvalPorts.free();
    registry.add("server.port", () -> port);
    registry.add("orchestrator.gate-url", () -> "http://127.0.0.1:" + port + "/api/agent");
    java.nio.file.Files.createDirectories(workspace.resolve("root"));
    ShippedRoot.copyInto(workspace.resolve("root"));
    java.nio.file.Files.createDirectories(workspace.resolve("shop"));
    java.nio.file.Files.writeString(
        workspace.resolve("root/jagt.yml"),
        """
        orchestrator:
          codeHost: replay
          projects:
            shop: { path: "%s", baseBranch: main }
        """
            .formatted(workspace.resolve("shop")));
    registry.add("orchestrator.root", () -> workspace.resolve("root").toString());
    registry.add("orchestrator.config-file", () -> workspace.resolve("root/jagt.yml").toString());
    registry.add("orchestrator.state-file", () -> workspace.resolve("root/state.json").toString());
  }

  @Autowired
  CommandMappingEvalTest(
      StateService stateService, PaletteContext board, CommandAssistant assistant) {
    this.stateService = stateService;
    this.board = board;
    this.assistant = assistant;
  }

  @BeforeEach
  void fourTasksBetweenThemOfferingEveryVerbTheRowsAskFor() {
    stateService.putTask(
        "ABC-23",
        TaskStateBuilder.of("shop", workspace.resolve("ABC-23").toString(), TaskStatus.PLAN_PENDING)
            .ticket(tb -> tb.alias("a4").title("Search ignores accented letters"))
            .build());
    stateService.putTask(
        "ABC-42",
        TaskStateBuilder.of(
                "shop", workspace.resolve("ABC-42").toString(), TaskStatus.REVIEW_PENDING)
            .mrUrl("https://example.invalid/shop/merge_requests/1")
            .ticket(tb -> tb.alias("a1").title("Login form rejects a valid e-mail"))
            .build());
    stateService.putTask(
        "ABC-7",
        TaskStateBuilder.of("shop", workspace.resolve("ABC-7").toString(), TaskStatus.CI_POLLING)
            .mrUrl("https://example.invalid/shop/merge_requests/2")
            .ticket(tb -> tb.alias("a2").title("Cart total ignores the discount"))
            .build());
    stateService.putTask(
        "ABC-15",
        TaskStateBuilder.of("shop", workspace.resolve("ABC-15").toString(), TaskStatus.DEPLOYED)
            .mrUrl("https://example.invalid/shop/merge_requests/3")
            .ticket(tb -> tb.alias("a3").title("Checkout times out on a slow network"))
            .work(wb ->
                wb.deployment(
                    new Deployment(
                        1,
                        List.of(Deployment.Target.of("shop", "dev").withMerge("c0ffee1")),
                        1,
                        null)))
            .build());
  }

  @ParameterizedTest
  @MethodSource("cases")
  void mapsTheOperatorsOwnWordsOntoOneCommandAndOneTask(CommandMappingCase expected) {
    DoubleAdder paid = new DoubleAdder();
    Supplier<Answer<CommandProposal>> asked =
        () -> {
          Answer<CommandProposal> answer = assistant.mapCommand(expected.request(), board.menu());
          paid.add(answer.usage().costUsd());
          return answer;
        };
    Consumer<Answer<CommandProposal>> stalledUnless =
        answer -> {
          if (Boolean.getBoolean("eval.local") && answer.usage().costUsd() > 0) {
            throw EvalStalled.because(
                "the local model failed and the cloud answered: " + answer.failure());
          }
          if (answer.facts().isEmpty()) {
            throw EvalStalled.because("no proposal: " + answer.failure());
          }
        };
    EvalQuorum.configured()
        .hold(
            expected.request(),
            () -> OptionalDouble.of(paid.sum()),
            () -> {
              Answer<CommandProposal> answer = asked.get();
              stalledUnless.accept(answer);
              assertThat(answer.facts().orElseThrow().command()).isEqualTo(expected.command());
              assertThat(answer.facts().orElseThrow().task())
                  .isIn(expected.taskId(), expected.taskAlias());
              assertThat(answer.facts().orElseThrow().ticket()).isEqualTo(expected.ticket());
            });
  }

  static java.util.List<CommandMappingCase> cases() {
    return CommandMappingCase.matrix();
  }
}
