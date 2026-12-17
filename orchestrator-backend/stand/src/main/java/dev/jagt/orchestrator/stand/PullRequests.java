package dev.jagt.orchestrator.stand;

import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

public final class PullRequests {

  private final JsonFolder folder;

  PullRequests(JsonFolder folder) {
    this.folder = folder;
  }

  public synchronized ObjectNode seedPull(
      int number, String title, String description, String author, String head, String diff) {
    ObjectNode pull = folder.object();
    pull.put("number", number).put("title", title).put("description", description);
    pull.put("author", author).put("head", head).put("diff", diff);
    pull.put("state", StandStore.OPEN).put("awaiting", !StandStore.ACTOR.equals(author));
    folder.write(number + ".json", pull);
    return pull;
  }

  public synchronized ObjectNode pull(int number) {
    String file = number + ".json";
    if (!folder.exists(file)) {
      throw new StandFailure("no pull request " + number);
    }
    return folder.read(file);
  }

  public synchronized List<JsonNode> awaitingPulls() {
    List<JsonNode> awaiting = new ArrayList<>();
    folder
        .readAll()
        .forEach(pull -> {
          if (pull.path("awaiting").asBoolean()
              && StandStore.OPEN.equals(pull.path("state").asString())) {
            awaiting.add(pull);
          }
        });
    return awaiting;
  }

  public synchronized ObjectNode updatePullState(int number, String state) {
    ObjectNode pull = pull(number).put("state", state);
    folder.write(number + ".json", pull);
    return pull;
  }
}
