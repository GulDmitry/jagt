package dev.jagt.orchestrator.board;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import dev.jagt.orchestrator.e2e.FakeRefusingProcesses;
import dev.jagt.orchestrator.job.tracker.TicketPrefetchJob;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class BoardCardTicketLinkTest extends BoardPageContext {

  private final TicketPrefetchJob ticketPrefetch;

  private final FakeRefusingProcesses processes;

  @Autowired
  BoardCardTicketLinkTest(
      FakeBreakableJob breakable,
      StateService state,
      TicketPrefetchJob ticketPrefetch,
      FakeRefusingProcesses processes) {
    super(breakable, state);
    this.ticketPrefetch = ticketPrefetch;
    this.processes = processes;
  }

  @Test
  void opensTheTicketFromTheTaskNumber() {
    getState()
        .putTask(
            "ABC-1",
            alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
                .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-1"))
                .build());

    openLiveBoard();

    assertThat(getPage().locator("article a.id"))
        .hasAttribute("href", "https://tracker.example/ABC-1");
  }

  @Test
  void prefetchingTheTicketOfWorkingTaskStartsNoHostCommand() {
    TaskState linked =
        alphaTask("ABC-1", TaskStatus.IN_PROGRESS)
            .ticket(tb -> tb.ticketUrl("https://tracker.example/ABC-1"))
            .build();
    getState().putTask("ABC-1", linked);

    ticketPrefetch.run("ABC-1", linked);

    org.assertj.core.api.Assertions.assertThat(processes.drainRefused()).isEmpty();
  }

  @Test
  void showsTheTaskNumberAsPlainTextWhenNoTrackerGaveItUrl() {
    getState().putTask("ABC-1", alphaTask("ABC-1", TaskStatus.IN_PROGRESS).build());

    openLiveBoard();

    assertThat(getPage().locator("article a.id")).hasCount(0);
  }

  @Test
  void showsHandEditedAliasAsTextRatherThanAsMarkup() {
    getState()
        .putTask(
            "ABC-1",
            TaskStateBuilder.of(
                    "alpha",
                    BoardRootModel.ROOT.resolve("ABC-1-alpha").toString(),
                    TaskStatus.IN_PROGRESS)
                .standing(sb -> sb.lastActiveAt(getBreakable().nowMillis()))
                .ticket(tb -> tb.alias("a1<b>x</b>"))
                .build());

    openLiveBoard();

    assertThat(getPage().locator("article .alias")).hasText("a1<b>x</b>");
    assertThat(getPage().locator("article .alias b")).hasCount(0);
  }
}
