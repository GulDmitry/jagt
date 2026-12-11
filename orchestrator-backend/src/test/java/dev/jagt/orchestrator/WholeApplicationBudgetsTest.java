package dev.jagt.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.config.role.brief.SessionBrief;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.surface.mcp.McpProtocolService;
import dev.jagt.orchestrator.surface.mcp.McpTools;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.Step;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.context.ApplicationContext;
import tools.jackson.databind.ObjectMapper;

class WholeApplicationBudgetsTest extends WholeApplication {

  @Autowired
  WholeApplicationBudgetsTest(ApplicationContext context) {
    super(context);
  }

  @ParameterizedTest
  @CsvSource({"master,14", "sub-agent,5"})
  void theToolsListAnswerOfEachScopeStaysUnderItsKilobyteBudget(String scope, int budgetKb) {
    ObjectMapper mapper = context().getBean(ObjectMapper.class);
    StateService state = mock(StateService.class);
    when(state.findByWorktree("/work/ABC-1"))
        .thenReturn(
            Optional.of(
                Map.entry(
                    "ABC-1",
                    TaskStateBuilder.of("proj", "/work/ABC-1", TaskStatus.IN_PROGRESS).build())));
    Properties buildEntries = new Properties();
    buildEntries.setProperty("version", "1.2.3");
    McpProtocolService protocol =
        new McpProtocolService(
            mapper,
            new BuildProperties(buildEntries),
            state,
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC),
            List.copyOf(context().getBeansOfType(McpTools.class).values()));

    String answer =
        protocol
            .handle(
                mapper.readTree("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"),
                "master".equals(scope) ? null : "/work/ABC-1",
                "master".equals(scope))
            .orElseThrow()
            .path("result")
            .toString();

    assertThat(answer.getBytes(StandardCharsets.UTF_8).length)
        .as("tools/list bytes for %s", scope)
        .isLessThan(budgetKb * 1024);
  }

  @Test
  void theSubagentLaunchInstructionStaysUnderItsKilobyteBudget() {
    SessionBrief brief = context().getBean(SessionBrief.class);

    String launch = brief.line(Step.START) + brief.section(Step.CONTEXT).orElse("");

    assertThat(launch.getBytes(StandardCharsets.UTF_8).length)
        .as("launch instruction bytes")
        .isLessThan(9 * 1024);
  }
}
