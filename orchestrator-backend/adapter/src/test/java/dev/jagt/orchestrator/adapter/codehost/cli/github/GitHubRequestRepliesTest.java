package dev.jagt.orchestrator.adapter.codehost.cli.github;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.codehost.OpenThreads;
import dev.jagt.orchestrator.task.observe.HostId;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.RoundIds;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class GitHubRequestRepliesTest {

  private static final String ROUND_PAGE =
      """
      {"data":{"viewer":{"login":"bot"},"repository":{"pullRequest":{"headRefOid":"abc123",
      "reviewThreads":{"nodes":[
      {"id":"T1","isResolved":false,"comments":{"nodes":[
        {"databaseId":11,"body":"fix","author":{"login":"rev"}}]}},
      {"id":"T2","isResolved":true,"comments":{"nodes":[
        {"databaseId":21,"body":"ok","author":{"login":"rev"}}]}},
      {"id":"T3","isResolved":false,"comments":{"nodes":[
        {"databaseId":31,"body":"x","author":{"login":"rev"}},
        {"databaseId":32,"body":"done","author":{"login":"bot"}}]}}]}}}}}
      """;

  @Test
  void listsEveryNoteOfEachResolvedThreadInOrderAndNoneOfAnUnresolvedOne() {
    String output =
        """
        {"data":{"repository":{"pullRequest":{"reviewThreads":{"nodes":[
        {"isResolved":false,"comments":{"nodes":[{"databaseId":1}]}},
        {"isResolved":true,"comments":{"nodes":[{"databaseId":2},{"databaseId":3}]}},
        {"isResolved":true,"comments":{"nodes":[{"databaseId":4}]}}]}}}}}
        """;

    List<String> resolved = GitHubRequestReplies.resolved(List.of(output));

    assertThat(resolved).containsExactly("2", "3", "4");
  }

  @Test
  void listsNoNoteWhereTheRequestHasNoThread() {
    String output =
        "{\"data\":{\"repository\":{\"pullRequest\":{\"reviewThreads\":{\"nodes\":[]}}}}}";

    assertThat(GitHubRequestReplies.resolved(List.of(output))).isEmpty();
  }

  @Test
  void namesTheCursorOfTheNextPageOfThreadsWhereThereIsOne() {
    String output =
        "{\"data\":{\"repository\":{\"pullRequest\":{\"reviewThreads\":"
            + "{\"pageInfo\":{\"hasNextPage\":true,\"endCursor\":\"c1\"},\"nodes\":[]}}}}}";

    assertThat(GitHubRequestReplies.nextCursor(output)).isEqualTo("c1");
  }

  @Test
  void namesNoCursorOnTheLastPageOfThreads() {
    String output =
        "{\"data\":{\"repository\":{\"pullRequest\":{\"reviewThreads\":"
            + "{\"pageInfo\":{\"hasNextPage\":false,\"endCursor\":\"c9\"},\"nodes\":[]}}}}}";

    assertThat(GitHubRequestReplies.nextCursor(output)).isEmpty();
  }

  @Test
  void countsTheUnresolvedThreadsOfEveryPage() {
    String first =
        "{\"data\":{\"viewer\":{\"login\":\"agent\"},\"repository\":{\"pullRequest\":"
            + "{\"reviewThreads\":{\"nodes\":[{\"isResolved\":false,\"comments\":{\"nodes\":"
            + "[{\"databaseId\":1,\"author\":{\"login\":\"mia\"}}]}}]}}}}}";
    String second =
        "{\"data\":{\"repository\":{\"pullRequest\":{\"reviewThreads\":{\"nodes\":"
            + "[{\"isResolved\":false,\"comments\":{\"nodes\":"
            + "[{\"databaseId\":2,\"author\":{\"login\":\"mia\"}}]}}]}}}}}";

    OpenThreads open = GitHubRequestReplies.openThreads(List.of(first, second));

    assertThat(open.total()).isEqualTo(2);
    assertThat(open.newestNotes()).containsExactly("1", "2");
  }

  @Test
  void roundNamesEachThreadAwaitingAnswerWithItsNewestCommentAndTheHead() {
    RoundIds round = GitHubRounds.roundIds(List.of(ROUND_PAGE), false);

    assertThat(round)
        .isEqualTo(
            new RoundIds.Read(
                List.of(new RoundIds.OpenThread(new HostId("T1"), new HostId("11"))),
                Optional.of(new HostId("abc123")),
                List.of()));
  }

  @Test
  void roundNamesNoHeadWhereTheHostGivesNone() {
    String page =
        "{\"data\":{\"viewer\":{\"login\":\"bot\"},\"repository\":{\"pullRequest\":"
            + "{\"reviewThreads\":{\"nodes\":[]}}}}}";

    RoundIds round = GitHubRounds.roundIds(List.of(page), false);

    assertThat(round).isEqualTo(new RoundIds.Read(List.of(), Optional.empty(), List.of()));
  }

  @Test
  void roundIsUnreadCappedWhereThePagesStopShortOfTheThreads() {
    RoundIds round = GitHubRounds.roundIds(List.of(ROUND_PAGE), true);

    assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.CAPPED));
  }

  @Test
  void roundIsUnreadUnparsedWhereOneThreadNamesNoId() {
    String page =
        "{\"data\":{\"viewer\":{\"login\":\"bot\"},\"repository\":{\"pullRequest\":"
            + "{\"reviewThreads\":{\"nodes\":[{\"isResolved\":false,\"comments\":{\"nodes\":"
            + "[{\"databaseId\":5,\"body\":\"x\",\"author\":{\"login\":\"rev\"}}]}}]}}}}}";

    RoundIds round = GitHubRounds.roundIds(List.of(page), false);

    assertThat(round).isEqualTo(RoundIds.unread(Observation.Cause.UNPARSED));
  }
}
