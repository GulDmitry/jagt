package dev.jagt.orchestrator.stand.realwork.live;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.stand.StandBoard;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class LiveHumanTest {

  private final JsonMapper mapper = JsonMapper.builder().build();
  private final StandBoard board = mock(StandBoard.class);
  private final List<String> notes = new ArrayList<>();

  @Test
  void answersOneQuestionOnceWhileTheTimestampMovesAfterTheAnswer() {
    when(board.tasks()).thenReturn(mapper.readTree("{\"tasks\": []}"));
    JsonNode asked =
        mapper.readTree(
            "{\"tasks\": {\"ABC-42\": {\"report\": \"QUESTION\", \"lastActiveTimestamp\": 7}}}");
    JsonNode answered =
        mapper.readTree(
            "{\"tasks\": {\"ABC-42\": {\"report\": \"QUESTION\", \"lastActiveTimestamp\": 9}}}");
    LiveHuman human = new LiveHuman(board, "drop it", notes::add);

    human.act(asked);
    human.act(answered);

    verify(board, times(1)).say("ABC-42", "drop it");
    assertThat(notes).containsExactly("human answered on ABC-42: drop it");
  }

  @Test
  void answersAgainWhenTheTaskAsksAgainLater() {
    when(board.tasks()).thenReturn(mapper.readTree("{\"tasks\": []}"));
    JsonNode first =
        mapper.readTree(
            "{\"tasks\": {\"ABC-42\": {\"report\": \"QUESTION\", \"lastActiveTimestamp\": 7}}}");
    JsonNode between =
        mapper.readTree(
            "{\"tasks\": {\"ABC-42\": {\"report\": \"DONE\", \"lastActiveTimestamp\": 8}}}");
    JsonNode second =
        mapper.readTree(
            "{\"tasks\": {\"ABC-42\": {\"report\": \"QUESTION\", \"lastActiveTimestamp\": 9}}}");
    LiveHuman human = new LiveHuman(board, "drop it", notes::add);

    human.act(first);
    human.act(between);
    human.act(second);

    verify(board, times(2)).say("ABC-42", "drop it");
  }

  @Test
  void leavesTaskAloneThatReportsNoQuestion() {
    when(board.tasks()).thenReturn(mapper.readTree("{\"tasks\": []}"));
    JsonNode working =
        mapper.readTree(
            "{\"tasks\": {\"ABC-42\": {\"report\": \"DONE\", \"lastActiveTimestamp\": 7}}}");

    new LiveHuman(board, "drop it", notes::add).act(working);

    verify(board, never()).say(anyString(), anyString());
  }

  @Test
  void leavesQuestionToWaitWhenTheCaseOwesNoReply() {
    when(board.tasks()).thenReturn(mapper.readTree("{\"tasks\": []}"));
    JsonNode asked =
        mapper.readTree(
            "{\"tasks\": {\"ABC-42\": {\"report\": \"QUESTION\", \"lastActiveTimestamp\": 7}}}");

    new LiveHuman(board, "", notes::add).act(asked);

    verify(board, never()).say(anyString(), anyString());
  }

  @Test
  void approvesPlanWaitingForTheHuman() {
    when(board.tasks())
        .thenReturn(
            mapper.readTree(
                """
                {"tasks":[{"id":"ABC-42","status":"PLAN_PENDING","history":[{}],
                  "actions":[{"id":"approve-plan","primary":false}]}]}\
                """));
    when(board.press("ABC-42", "approve-plan")).thenReturn(mapper.createObjectNode());

    new LiveHuman(board, "", notes::add).act(mapper.readTree("{\"tasks\": {}}"));

    verify(board).press("ABC-42", "approve-plan");
    assertThat(notes).hasSize(1);
  }
}
