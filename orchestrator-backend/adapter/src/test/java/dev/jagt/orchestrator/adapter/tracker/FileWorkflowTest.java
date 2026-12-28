package dev.jagt.orchestrator.adapter.tracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.TrackerConfig;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.task.ticket.TicketFacts;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class FileWorkflowTest {

  private final ConfigService configService = mock(ConfigService.class);
  private final FileWorkflow workflow = new FileWorkflow(configService);

  @ParameterizedTest
  @CsvSource({"open,true", "OPEN,true", "done,false", "'',false"})
  void startsWorkOnlyOnTheConfiguredStartStatus(String status, boolean starts) {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    TrackerConfig.defaults()
                        .withWorkflow("file")
                        .withStartStatus("open")
                        .withDoneStatus("done")));

    assertThat(workflow.startsWork(TicketFacts.defaults().withTrackerStatus(status)))
        .isEqualTo(starts);
  }

  @Test
  @Tag("scenario:task-start/a-task-starts")
  void handsTheSessionTheItemsTextWhereNoMcpServerHoldsIt(@TempDir Path dir) throws IOException {
    Path file = dir.resolve("work.md");
    Files.writeString(file, "- [ ] **ABC-42 — A title**\n  the body\n- [ ] **ABC-7 — Other**\n");
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults().withTracker(TrackerConfig.defaults().withFile(file.toString())));

    String hint = workflow.detailsHint(TicketFacts.defaults().withKey("ABC-42"));

    assertThat(hint).contains("A title\n  the body").doesNotContain("Other").doesNotContain("MCP");
  }

  @Test
  void pointsTheSessionToTheMcpServerWhenTheFileIsUnreadable(@TempDir Path dir) {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(TrackerConfig.defaults().withFile(dir.resolve("none.md").toString())));

    assertThat(workflow.detailsHint(TicketFacts.defaults().withKey("ABC-42")))
        .contains("issue-tracker MCP");
  }

  @ParameterizedTest
  @CsvSource({"done,true", "open,false"})
  void closesWorkOnlyOnTheConfiguredDoneStatus(String status, boolean closes) {
    when(configService.load())
        .thenReturn(
            ConfigFile.defaults()
                .withTracker(
                    TrackerConfig.defaults()
                        .withWorkflow("file")
                        .withStartStatus("open")
                        .withDoneStatus("done")));

    assertThat(workflow.closesWork(TicketFacts.defaults().withTrackerStatus(status)))
        .isEqualTo(closes);
  }

  @Test
  void startsNothingWhenNoStartStatusIsConfigured() {
    when(configService.load())
        .thenReturn(ConfigFile.defaults().withTracker(TrackerConfig.defaults()));

    assertThat(workflow.startsWork(TicketFacts.defaults().withTrackerStatus("open"))).isFalse();
  }

  @ParameterizedTest
  @CsvSource({"ABC-42,true", "AB1-7,true", "abc-42,false", "ABC-,false", "A-1,false"})
  void takesOnlyAnItemKeyAsName(String name, boolean isKey) {
    assertThat(workflow.isItemKey(name)).isEqualTo(isKey);
  }
}
