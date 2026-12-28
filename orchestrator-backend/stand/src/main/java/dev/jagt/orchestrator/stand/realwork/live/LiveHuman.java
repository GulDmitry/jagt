package dev.jagt.orchestrator.stand.realwork.live;

import dev.jagt.orchestrator.stand.HumanStub;
import dev.jagt.orchestrator.stand.StandBoard;
import dev.jagt.orchestrator.stand.StandMode;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;

/**
 * The human of a live run: presses the plan approval and the deploy, and answers each question
 * once: the answer itself moves {@code lastActiveTimestamp}, so a question ends only when the task
 * reports something else. A blank reply leaves a question to wait.
 */
public final class LiveHuman {

  private static final String QUESTION = "QUESTION";

  private final StandBoard board;
  private final String reply;
  private final Consumer<String> note;
  private final HumanStub verbs = new HumanStub(StandMode.JUDGE);
  private final Set<String> answered = new HashSet<>();

  public LiveHuman(StandBoard board, String reply, Consumer<String> note) {
    this.board = board;
    this.reply = reply;
    this.note = note;
  }

  public void act(JsonNode state) {
    verbs.take(board.tasks(), board, note);
    if (reply.isBlank()) {
      return;
    }
    for (Map.Entry<String, JsonNode> task : state.path("tasks").properties()) {
      JsonNode body = task.getValue();
      if (QUESTION.equals(body.path("report").asString())) {
        if (answered.add(task.getKey())) {
          board.say(task.getKey(), reply);
          note.accept("human answered on " + task.getKey() + ": " + reply);
        }
      } else {
        answered.remove(task.getKey());
      }
    }
  }
}
