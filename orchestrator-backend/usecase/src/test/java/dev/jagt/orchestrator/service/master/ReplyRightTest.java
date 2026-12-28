package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.service.CaseDoor;
import dev.jagt.orchestrator.service.ConfigFile;
import dev.jagt.orchestrator.service.ConfigFile.ArbiterConfig;
import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.service.review.UnknownAuthors;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.TaskStateBuilder;
import dev.jagt.orchestrator.task.TaskStatus;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReplyRightTest {

  private final CaseDoor door = mock(CaseDoor.class);
  private final StateService state = mock(StateService.class);
  private final UnknownAuthors authors = mock(UnknownAuthors.class);
  private final ReplyRight right = new ReplyRight(door, state, authors);

  @Test
  void forbidsTheMasterFromAnsweringPersonWhereThatRightWasWithheld() {
    ConfigFile config =
        ConfigFile.defaults()
            .withArbiter(ArbiterConfig.defaults().withMode("act").withMine(List.of("reply")));

    Optional<String> step =
        OriginContext.as(ActionOrigin.MASTER, () -> right.repliesStep("ABC-42", config));

    assertThat(step)
        .hasValueSatisfying(text -> assertThat(text).contains("may not answer a person"));
  }

  @Test
  void holdsNothingOfTheHumansOwnShipWhereTheRightWasWithheld() {
    ConfigFile config =
        ConfigFile.defaults()
            .withArbiter(ArbiterConfig.defaults().withMode("act").withMine(List.of("reply")));

    Optional<String> step =
        OriginContext.as(ActionOrigin.BOARD, () -> right.repliesStep("ABC-42", config));

    assertThat(step).isEmpty();
  }

  @Test
  void forbidsTheShipWhereNoCaseLetsTheMasterReply() {
    ConfigFile config =
        ConfigFile.defaults()
            .withArbiter(ArbiterConfig.defaults().withMode("act").withMine(List.of()));
    when(door.presses(anyString(), anyString())).thenReturn(false);

    Optional<String> step = right.repliesStep("ABC-42", config);

    assertThat(step).isPresent();
  }

  @Test
  void holdsNothingWhereOneCaseLetsTheMasterReply() {
    ConfigFile config =
        ConfigFile.defaults()
            .withArbiter(ArbiterConfig.defaults().withMode("act").withMine(List.of()));
    when(door.presses(anyString(), anyString())).thenReturn(true);

    Optional<String> step = right.repliesStep("ABC-42", config);

    assertThat(step).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "MASTER, reply, false",
    "MASTER, deploy, true",
    "BOARD, reply, true",
    "BOARD, deploy, true"
  })
  void postsPersonRepliesToTheMasterOnlyWhereMineKeepsNoReply(
      ActionOrigin origin, String mine, boolean posted) {
    ConfigFile config =
        ConfigFile.defaults()
            .withArbiter(new ConfigFile.ArbiterConfig("act", null, null, List.of(mine), null));

    boolean posts = OriginContext.as(origin, () -> right.postsPersonReplies(config));

    assertThat(posts).isEqualTo(posted);
  }

  @Test
  void readsAgainTheUnknownAuthorsOfTheTaskItIsAskedAbout() {
    TaskState task = TaskStateBuilder.of("demo", "/wt", TaskStatus.REVIEW_PENDING).build();
    when(state.task("ABC-42")).thenReturn(Optional.of(task));

    right.repliesStep("ABC-42", ConfigFile.defaults());

    verify(authors).relabel("ABC-42", task);
  }
}
