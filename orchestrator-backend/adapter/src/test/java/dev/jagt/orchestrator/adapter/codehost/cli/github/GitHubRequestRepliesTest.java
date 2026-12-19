package dev.jagt.orchestrator.adapter.codehost.cli.github;

import static org.assertj.core.api.Assertions.assertThat;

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

    List<String> resolved = GitHubRequestReplies.resolved(output);

    assertThat(resolved).containsExactly("2", "3", "4");
  }

  @Test
  void listsNoNoteWhereTheRequestHasNoThread() {
    String output =
        "{\"data\":{\"repository\":{\"pullRequest\":{\"reviewThreads\":{\"nodes\":[]}}}}}";

    assertThat(GitHubRequestReplies.resolved(output)).isEmpty();
  }
}
