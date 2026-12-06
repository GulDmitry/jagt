package dev.jagt.orchestrator.stand;

import java.util.List;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

public final class MergeRequests {

  private final JsonFolder folder;
  private final String baseUrl;

  MergeRequests(JsonFolder folder, String baseUrl) {
    this.folder = folder;
    this.baseUrl = baseUrl;
  }

  public synchronized ObjectNode createRequest(
      String source, String target, String title, String description) {
    Optional<JsonNode> open =
        allRequests().stream()
            .filter(r ->
                "open".equals(r.path("state").asString())
                    && r.path("sourceBranch").asString().equals(source))
            .findFirst();
    if (open.isPresent()) {
      return (ObjectNode) open.get();
    }
    int id = allRequests().size() + 1;
    ObjectNode request = folder.object();
    request.put("id", id).put("url", baseUrl + "/requests/" + id);
    request.put("sourceBranch", source).put("targetBranch", target);
    request.put("title", title).put("description", description);
    request.put("state", "open").put("pipeline", "running");
    request.putArray("threads");
    return save(request);
  }

  public synchronized ObjectNode updateRequest(int id, String title, String description) {
    ObjectNode request = request(id);
    request.put("title", title);
    request.put("description", description);
    return save(request);
  }

  public synchronized ObjectNode request(int id) {
    String file = id + ".json";
    if (!folder.exists(file)) {
      throw new StandFailure("no merge request " + id);
    }
    return folder.read(file);
  }

  public synchronized List<JsonNode> allRequests() {
    return folder.readAllById();
  }

  public synchronized ObjectNode updatePipeline(int id, String pipeline) {
    return save(request(id).put("pipeline", pipeline));
  }

  synchronized ObjectNode save(ObjectNode request) {
    folder.write(request.path("id").asInt() + ".json", request);
    return request;
  }
}
