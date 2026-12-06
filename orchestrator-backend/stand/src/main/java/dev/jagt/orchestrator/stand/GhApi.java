package dev.jagt.orchestrator.stand;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

final class GhApi {

  private static final Pattern POSTED =
      Pattern.compile("repos/.+/(?:issues|pulls)/(\\d+)/comments(?:/(\\d+)/replies)?");
  private static final Pattern REACTED = Pattern.compile("comments/(\\d+)/reactions");

  private final JsonMapper mapper = JsonMapper.builder().build();
  private final StandStore store;
  private final GhRefusal refusal;
  private final AtomicReference<Runnable> afterPost;

  GhApi(StandStore store, GhRefusal refusal, AtomicReference<Runnable> afterPost) {
    this.store = store;
    this.refusal = refusal;
    this.afterPost = afterPost;
  }

  String api(List<String> args) {
    if (args.contains("graphql")) {
      return graphql(Integer.parseInt(GhFlags.fields(args).getOrDefault("number", "0")));
    }
    String endpoint = args.stream().filter(arg -> arg.startsWith("repos/")).findFirst().orElse("");
    String method = args.contains("-X") ? GhFlags.value(args, "-X") : "GET";
    if ("POST".equals(method) && POSTED.matcher(endpoint).matches()) {
      return post(endpoint, GhFlags.fields(args));
    }
    if (writes(method, endpoint)) {
      throw refusal.approval(args);
    }
    Matcher reacted = REACTED.matcher(endpoint);
    if (!reacted.find()) {
      throw refusal.refuse(args);
    }
    return reactions(store.notes().note(Integer.parseInt(reacted.group(1))));
  }

  private static boolean writes(String method, String endpoint) {
    return !"GET".equals(method) || endpoint.endsWith("/reviews") || endpoint.endsWith("/merge");
  }

  private String reactions(JsonNode note) {
    ArrayNode reactions = mapper.createArrayNode();
    for (int i = 0; i < note.path("likes").asInt(); i++) {
      reactions.addObject().put("content", "+1");
    }
    for (int i = 0; i < note.path("dislikes").asInt(); i++) {
      reactions.addObject().put("content", "-1");
    }
    return reactions.toString();
  }

  private String post(String endpoint, Map<String, String> fields) {
    Matcher posted = POSTED.matcher(endpoint);
    posted.matches();
    int parent = posted.group(2) == null ? 0 : Integer.parseInt(posted.group(2));
    ObjectNode note =
        store
            .notes()
            .addNote(
                Integer.parseInt(posted.group(1)),
                StandStore.ACTOR,
                "actor",
                fields.getOrDefault("body", ""),
                fields.getOrDefault("path", ""),
                parent);
    afterPost.get().run();
    return mapper.createObjectNode().put("id", note.path("id").asInt()).toString();
  }

  private String graphql(int number) {
    ObjectNode request = mapper.createObjectNode();
    ObjectNode data = request.putObject("data");
    data.putObject("viewer").put("login", StandStore.ACTOR);
    ObjectNode pull = data.putObject("repository").putObject("pullRequest");
    ArrayNode comments = pull.putObject("comments").putArray("nodes");
    ArrayNode threads = pull.putObject("reviewThreads").putArray("nodes");
    Map<String, ArrayNode> byThread = new HashMap<>();
    for (JsonNode note : store.notes().forPull(number)) {
      String thread = note.path("thread").asString();
      if (thread.isEmpty()) {
        comment(comments.addObject(), note);
        continue;
      }
      byThread
          .computeIfAbsent(thread, id -> thread(threads, id, note))
          .addObject()
          .put("databaseId", 0);
      ArrayNode nodes = byThread.get(thread);
      comment((ObjectNode) nodes.get(nodes.size() - 1), note);
    }
    return request.toString();
  }

  private static ArrayNode thread(ArrayNode threads, String id, JsonNode first) {
    ObjectNode node = threads.addObject().put("id", id);
    node.put("isResolved", first.path("resolved").asBoolean());
    return node.putObject("comments").putArray("nodes");
  }

  private static void comment(ObjectNode into, JsonNode note) {
    into.put("databaseId", note.path("id").asInt()).put("body", note.path("body").asString());
    into.put("path", note.path("path").asString());
    into.putObject("author")
        .put("login", note.path("author").asString())
        .put("__typename", "bot".equals(note.path("kind").asString()) ? "Bot" : "User");
  }
}
