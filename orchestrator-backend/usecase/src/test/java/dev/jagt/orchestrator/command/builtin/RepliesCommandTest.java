package dev.jagt.orchestrator.command.builtin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.command.ReviewRepliesReport;
import dev.jagt.orchestrator.flow.Composition;
import dev.jagt.orchestrator.flow.FlowRules;
import dev.jagt.orchestrator.flow.TaskChart;
import dev.jagt.orchestrator.flow.view.RoundState;
import dev.jagt.orchestrator.flow.view.TaskView;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.review.AutoReviewWatch;
import dev.jagt.orchestrator.task.turn.AgentReport;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RepliesCommandTest {

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void isOfferedOnCardExactlyWhenItsRoundDraftedReplies(boolean drafted) {
    TaskView card =
        TaskView.of(
            new FlowRules(new TaskChart(Composition.builtIn())),
            "ABC-1",
            TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build(),
            RoundState.of(AgentReport.PLAIN, drafted),
            AutoReviewWatch.none(),
            Map.of());

    assertThat(
            new RepliesCommand(mock(ReviewRepliesReport.class), mock(ReplyPosts.class))
                .offeredOn(card))
        .isEqualTo(drafted);
  }

  @Test
  void rendersTheDraftedRepliesWhereNoBodyIsSent() {
    ReviewRepliesReport replies = mock(ReviewRepliesReport.class);
    ReplyPosts posts = mock(ReplyPosts.class);
    when(replies.render("ABC-1")).thenReturn("the drafted replies");

    String answer = new RepliesCommand(replies, posts).run("ABC-1", " ");

    assertThat(answer).isEqualTo("the drafted replies");
    verifyNoInteractions(posts);
  }

  @Test
  void postsThePickedBlocksWhereOneBodyIsSent() {
    ReviewRepliesReport replies = mock(ReviewRepliesReport.class);
    ReplyPosts posts = mock(ReplyPosts.class);
    when(posts.press("ABC-1", "{\"21\":\"Done.\"}")).thenReturn("posted 1");

    String answer = new RepliesCommand(replies, posts).run("ABC-1", "{\"21\":\"Done.\"}");

    assertThat(answer).isEqualTo("posted 1");
    verifyNoInteractions(replies);
  }

  @Test
  void feedsTheRoundTab() {
    assertThat(new RepliesCommand(mock(ReviewRepliesReport.class), mock(ReplyPosts.class)).part())
        .isEqualTo("round");
  }
}
