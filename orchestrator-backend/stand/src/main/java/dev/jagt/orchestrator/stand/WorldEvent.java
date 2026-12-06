package dev.jagt.orchestrator.stand;

import dev.jagt.orchestrator.stand.invariant.TimelineFile;
import java.util.Objects;
import tools.jackson.databind.JsonNode;

@FunctionalInterface
public interface WorldEvent {

  boolean fire(StandWorld world);

  static WorldEvent reviewerThread(String body) {
    return world ->
        world
            .openRequest()
            .map(request -> {
              int id = request.path("id").asInt();
              world.store().addThread(id, "greet.sh", 2, body);
              world.note("reviewer thread on merge request " + id + ": " + body);
              return true;
            })
            .orElse(false);
  }

  static WorldEvent ownRequestListed(int number, String title) {
    return world -> {
      String branch = world.project().pushedBranch();
      if (branch.isBlank()) {
        return false;
      }
      String head = world.project().head(branch);
      world.store().seedPull(number, title, "", StandStore.ACTOR, head, world.project().diff(head));
      world.note("request " + number + " of " + branch + " listed on the host");
      return true;
    };
  }

  static WorldEvent deployBranchCommit(String file, String content, String message) {
    return world -> committed(world, file, content, message);
  }

  private static boolean committed(StandWorld world, String file, String content, String message) {
    return world
        .openRequest()
        .map(_ -> {
          String sha =
              world
                  .project()
                  .commitOnDeployBranch(world.scratch("outsider"), file, content, message);
          world.note(TimelineFile.wroteLine(sha));
          return true;
        })
        .orElse(false);
  }

  static WorldEvent humanLine(String line) {
    return world -> {
      if (world.relaysSeen() <= 0) {
        return false;
      }
      world.say(line);
      world.note("human typed: " + line);
      return true;
    };
  }

  static WorldEvent restart() {
    return restart(Restart.JVM);
  }

  static WorldEvent restart(Restart how) {
    return world -> {
      if (world.relaysSeen() <= 0) {
        return false;
      }
      world.note("jagt restarted while a step was pending");
      world.restart(how);
      return true;
    };
  }

  static WorldEvent redThenGreen() {
    return new WorldEvent() {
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
              world.store().updatePipeline(request, "failed");
              world.note("pipeline of merge request " + request + " set failed");
            });
        return false;
      }

      private boolean green(StandWorld world) {
        JsonNode open = world.store().request(request);
        if (Objects.equals(world.project().head(source(open)), head)) {
          return false;
        }
        world.store().updatePipeline(request, "running");
        world.note("pipeline of merge request " + request + " running again after a push");
        return true;
      }

      private String source(JsonNode open) {
        return open.path("sourceBranch").asString();
      }
    };
  }
}
