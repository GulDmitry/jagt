package dev.jagt.orchestrator.adapter.assistant;

import static dev.jagt.orchestrator.adapter.assistant.TestHeadlessClaudeBuilder.headlessClaude;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.jagt.orchestrator.adapter.FakeProcesses;
import dev.jagt.orchestrator.port.host.Processes;
import dev.jagt.orchestrator.protocol.TicketRead;
import dev.jagt.orchestrator.service.usage.UsageTracker;
import dev.jagt.orchestrator.task.usage.AssistantCallKind;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HeadlessClaudeCacheTtlTest {

  @ParameterizedTest
  @CsvSource({
    "INTAKE,10,ENABLE_PROMPT_CACHING_1H=1,FORCE_PROMPT_CACHING_5M=1",
    "INTAKE,3,FORCE_PROMPT_CACHING_5M=1,ENABLE_PROMPT_CACHING_1H=1",
    "TICKET_READ,10,FORCE_PROMPT_CACHING_5M=1,ENABLE_PROMPT_CACHING_1H=1"
  })
  void cachesOneKindForAnHourOnlyWhenItsCadenceOutlastsFiveMinutes(
      AssistantCallKind kind, int cadence, String carried, String absent) {
    FakeProcesses runner =
        new FakeProcesses()
            .answering(new Processes.Result(0, "{\"structured_output\":{\"exists\":false}}", ""));
    var claude =
        headlessClaude()
            .withIntakeMinutes(cadence)
            .build(runner, mock(UsageTracker.class), mock(ReadOnlyTools.class));

    claude.read("Read ABC-42.", TicketRead.SCHEMA.json(), "ABC-42", kind);

    List<String> command = runner.command();
    assertThat(command).contains(carried).doesNotContain(absent);
  }
}
