package dev.jagt.orchestrator.stand;

import java.util.Objects;
import tools.jackson.databind.JsonNode;

final class RedThenGreen implements WorldEvent {

  private int request;
  private String head = "";

  @Override
  public boolean fire(StandWorld world) {
    return request == 0 ? red(world) : green(world);
  }

  private boolean red(StandWorld world) {
    world
        .openRequest()
        .filter(open -> "running".equals(open.path("pipeline").asString()))
        .ifPresent(open -> {
          request = open.path("id").asInt();
          head = world.project().head(source(open));
          world.store().requests().updatePipeline(request, "failed");
          world.note("pipeline of merge request " + request + " set failed");
        });
    return false;
  }

  private boolean green(StandWorld world) {
    JsonNode open = world.store().requests().request(request);
    if (Objects.equals(world.project().head(source(open)), head)) {
      return false;
    }
    world.store().requests().updatePipeline(request, "running");
    world.note("pipeline of merge request " + request + " running again after a push");
    return true;
  }

  private String source(JsonNode open) {
    return open.path("sourceBranch").asString();
  }
}
