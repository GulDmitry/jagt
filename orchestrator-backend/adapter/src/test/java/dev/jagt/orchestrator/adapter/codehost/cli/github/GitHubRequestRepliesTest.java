package dev.jagt.orchestrator.adapter.codehost.cli.github;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.codehost.OpenThreads;
import java.util.List;
import org.junit.jupiter.api.Test;

class GitHubRequestRepliesTest {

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
}
