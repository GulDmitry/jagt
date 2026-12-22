package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GitLabThreadsTest {

  private static final String PAGE =
      """
      [{"id":"d1","notes":[{"id":11,"resolvable":true,"resolved":false,
                            "author":{"username":"rev"},"body":"fix"}]},
       {"id":"d2","notes":[{"id":21,"resolvable":true,"resolved":true,
                            "author":{"username":"rev"},"body":"ok"}]},
       {"id":"d3","notes":[{"id":31,"resolvable":true,"resolved":false,
                            "author":{"username":"rev"},"body":"x"},
                           {"id":32,"resolvable":true,"resolved":false,
                            "author":{"username":"bot"},"body":"done"}]}]
      """;

  @Test
  void roundNamesEachThreadAwaitingAnswerWithItsNewestNoteAndTheHead() {
    RoundIds round =
        GitLabThreads.roundIds(List.of(PAGE), false, "bot", Optional.of(new HostId("abc123")));

    assertThat(round)
        .isEqualTo(
            new RoundIds.Read(
                List.of(new RoundIds.OpenThread(new HostId("d1"), new HostId("11"))),
                Optional.of(new HostId("abc123")),
                List.of()));
  }

  @Test
  void roundIsUnreadCappedWhereThePagesStopShortOfTheDiscussions() {
    RoundIds round = GitLabThreads.roundIds(List.of(PAGE), true, "bot", Optional.empty());

    assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.CAPPED));
  }

  @Test
  void roundNamesMoreThreadsThanTheTextListHolds() {
    String thread =
        """
        {"id":"t","notes":[{"id":100,"resolvable":true,"resolved":false,
                            "author":{"username":"rev"},"body":"x"}]}
        """;
    String page = "[" + String.join(",", Collections.nCopies(21, thread)) + "]";

    RoundIds round = GitLabThreads.roundIds(List.of(page), false, "bot", Optional.empty());

    assertThat(((RoundIds.Read) round).threads()).hasSize(21);
  }

  @Test
  void roundIsUnreadUnparsedWhereAnAwaitingThreadNamesNoId() {
    String page =
        """
        [{"notes":[{"id":5,"resolvable":true,"resolved":false,
                    "author":{"username":"rev"},"body":"x"}]}]
        """;

    RoundIds round = GitLabThreads.roundIds(List.of(page), false, "bot", Optional.empty());

    assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.UNPARSED));
  }
}
