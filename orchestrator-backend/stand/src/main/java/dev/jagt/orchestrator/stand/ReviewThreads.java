package dev.jagt.orchestrator.stand;

import java.util.List;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

public final class ReviewThreads {

  private final MergeRequests requests;

  ReviewThreads(MergeRequests requests) {
    this.requests = requests;
  }

  public ObjectNode addThread(int id, String file, int line, String body) {
    synchronized (requests) {
      ObjectNode request = requests.request(id);
      ArrayNode threads = (ArrayNode) request.path("threads");
      ObjectNode thread = threads.addObject();
      thread.put("id", threads.size()).put("file", file).put("line", line);
      thread.put("author", "reviewer").put("body", body).put("resolved", false);
      thread.putArray("replies");
      requests.save(request);
      return thread;
    }
  }

  public ObjectNode reply(int id, int threadId, String author, String body) {
    synchronized (requests) {
      ObjectNode request = requests.request(id);
      ObjectNode thread = thread(request, threadId);
      ((ArrayNode) thread.path("replies")).addObject().put("author", author).put("body", body);
      return requests.save(request);
    }
  }

  public ObjectNode resolve(int id, int threadId) {
    synchronized (requests) {
      ObjectNode request = requests.request(id);
      thread(request, threadId).put("resolved", true);
      return requests.save(request);
    }
  }

  /**
   * At least one thread is open, and the newest note on each open one is the agent's: the
   * reviewer's move.
   */
  public boolean awaitsTheReviewer() {
    synchronized (requests) {
      List<JsonNode> open =
          requests.allRequests().stream()
              .flatMap(request -> stream(request.path("threads")))
              .filter(thread -> !thread.path("resolved").asBoolean())
              .toList();
      return !open.isEmpty()
          && open.stream()
              .allMatch(thread -> {
                JsonNode replies = thread.path("replies");
                return replies.size() > 0
                    && "agent".equals(replies.get(replies.size() - 1).path("author").asString());
              });
    }
  }

  private static Stream<JsonNode> stream(JsonNode threads) {
    return StreamSupport.stream(threads.spliterator(), false);
  }

  private ObjectNode thread(ObjectNode request, int threadId) {
    for (JsonNode thread : request.path("threads")) {
      if (thread.path("id").asInt() == threadId) {
        return (ObjectNode) thread;
      }
    }
    throw new StandFailure(
        "no thread " + threadId + " on merge request " + request.path("id").asInt());
  }
}
