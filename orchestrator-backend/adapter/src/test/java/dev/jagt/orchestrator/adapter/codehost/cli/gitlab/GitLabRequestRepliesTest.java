package dev.jagt.orchestrator.adapter.codehost.cli.gitlab;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class GitLabRequestRepliesTest {

  @Test
  void listsEveryNoteOfDiscussionsWhoseResolvableNotesAreAllResolved() {
    String output =
        """
        [{"notes":[{"id":1,"resolvable":true,"resolved":true},
                   {"id":2,"resolvable":false,"resolved":false},
                   {"id":3,"resolvable":true,"resolved":true}]}]
        """;

    List<String> resolved = GitLabRequestReplies.resolved(output);

    assertThat(resolved).containsExactly("1", "2", "3");
  }

  @Test
  void listsNoNoteOfDiscussionsWithUnresolvedNotesOrWithNoneResolvable() {
    String output =
        """
        [{"notes":[{"id":1,"resolvable":true,"resolved":true},
                   {"id":2,"resolvable":true,"resolved":false}]},
         {"notes":[{"id":3,"resolvable":false,"resolved":false}]},
         {"notes":[]}]
        """;

    assertThat(GitLabRequestReplies.resolved(output)).isEmpty();
  }
}
