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
import java.io.IOException;
import java.nio.file.Files;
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
      throws IOException {
    int port = EvalPorts.free();
    registry.add("server.port", () -> port);
    registry.add("orchestrator.gate-url", () -> "http://127.0.0.1:" + port + "/api/agent");
    Files.createDirectories(workspace.resolve("root"));
    ShippedRoot.copyInto(workspace.resolve("root"));
    Files.createDirectories(workspace.resolve("shop"));
    Files.writeString(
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
    TestFourTasksBuilder.fourTasks().build(workspace).forEach(stateService::putTask);
  }

  @ParameterizedTest
  @MethodSource("cases")
  void mapsTheOperatorsOwnWordsOntoOneCommandAndOneTask(CommandMappingCase expected) {
    DoubleAdder paid = new DoubleAdder();
    Supplier<Answer<CommandProposal>> asked =
        () -> {
          Answer<CommandProposal> answer =
              assistant.mapCommand(
                  dev.jagt.orchestrator.service.assistant.prompt.CommandPrompts.map(
                      expected.request(), board.menu()),
                  board.menu());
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

  static List<CommandMappingCase> cases() {
    return CommandMappingCase.matrix();
  }
}
