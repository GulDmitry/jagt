package dev.jagt.orchestrator.stand;

import java.nio.file.Path;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

public interface StandWorld {

  StandStore store();

  StandProject project();

  Path scratch(String name);

  void note(String event);

  int relaysSeen();

  void say(String line);

  void restart(Restart how);

  default Optional<JsonNode> openRequest() {
    return store().requests().allRequests().stream()
        .filter(request -> "open".equals(request.path("state").asString()))
        .findFirst();
  }
}
