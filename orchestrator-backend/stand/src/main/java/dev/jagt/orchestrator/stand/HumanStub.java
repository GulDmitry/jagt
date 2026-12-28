package dev.jagt.orchestrator.stand;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import tools.jackson.databind.JsonNode;

public final class HumanStub {

  private static final String YOU = "YOU";
  private static final Set<String> DEPLOYABLE = Set.of("REVIEWED", "APPROVED");

  private final StandMode mode;
  private final Set<String> pressed = new HashSet<>();

  public HumanStub(StandMode mode) {
    this.mode = mode;
  }

  public void take(JsonNode board, StandBoard verbs, Consumer<String> note) {
    for (JsonNode task : board.path("tasks")) {
      press(task, verbs, note);
    }
  }

  public boolean nothingToPress(JsonNode board) {
    for (JsonNode task : board.path("tasks")) {
      for (JsonNode action : task.path("actions")) {
        if (wouldPress(task, action) && !pressed.contains(turn(task, action))) {
          return false;
        }
      }
    }
    return true;
  }

  private boolean wouldPress(JsonNode task, JsonNode action) {
    String verb = action.path("id").asString();
    return humanMove(task, action, verb) && mode.pressedByTheHuman(verb);
  }

  private static String turn(JsonNode task, JsonNode action) {
    return task.path("id").asString()
        + " "
        + task.path("history").size()
        + " "
        + action.path("id").asString();
  }

  private void press(JsonNode task, StandBoard verbs, Consumer<String> note) {
    String id = task.path("id").asString();
    for (JsonNode action : task.path("actions")) {
      String verb = action.path("id").asString();
      if (wouldPress(task, action) && pressed.add(turn(task, action))) {
        note.accept(
            "human pressed "
                + verb
                + " on "
                + id
                + ": "
                + verbs.press(id, verb).path("message").asString("").replaceAll("\\s+", " "));
      }
    }
  }

  private static boolean humanMove(JsonNode task, JsonNode action, String verb) {
    String status = task.path("status").asString();
    return switch (verb) {
      case null -> throw new IllegalArgumentException("verb is null");
      case "approve-plan" -> "PLAN_PENDING".equals(status);
      case "deploy" ->
          DEPLOYABLE.contains(status) && "green".equalsIgnoreCase(task.path("pipeline").asString());
      default -> YOU.equals(task.path("owner").asString()) && action.path("primary").asBoolean();
    };
  }
}
