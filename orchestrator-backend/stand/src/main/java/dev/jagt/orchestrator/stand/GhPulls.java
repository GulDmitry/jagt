package dev.jagt.orchestrator.stand;

import java.util.List;
import java.util.Locale;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

final class GhPulls {

  private final JsonMapper mapper = JsonMapper.builder().build();
  private final StandStore store;
  private final GhRefusal refusal;

  GhPulls(StandStore store, GhRefusal refusal) {
    this.store = store;
    this.refusal = refusal;
  }

  String pr(List<String> args) {
    String verb = args.size() > 1 ? args.get(1) : "";
    return switch (verb) {
      case "list" -> listed(args);
      case "view" -> view(args);
      case "diff" -> store.pulls().pull(GhFlags.pullOf(args.get(2))).path("diff").asString();
      case null, default -> throw unsupported(args, verb);
    };
  }

  private String listed(List<String> args) {
    if (!args.contains("--search")) {
      throw refusal.refuse(args);
    }
    return awaiting(GhFlags.value(args, "-R"));
  }

  private StandFailure unsupported(List<String> args, String verb) {
    return "review".equals(verb) || "merge".equals(verb)
        ? refusal.approval(args)
        : refusal.refuse(args);
  }

  private String awaiting(String repository) {
    ArrayNode list = mapper.createArrayNode();
    for (JsonNode pull : store.pulls().awaitingPulls()) {
      ObjectNode one = list.addObject();
      one.put("url", "https://" + repository + "/pull/" + pull.path("number").asInt());
      one.put("title", pull.path("title").asString());
      one.putObject("author").put("login", pull.path("author").asString());
      one.put("headRefOid", pull.path("head").asString());
    }
    return list.toString();
  }

  private String view(List<String> args) {
    if (args.contains("--jq")) {
      return "stand";
    }
    JsonNode pull = store.pulls().pull(GhFlags.pullOf(args.get(2)));
    return mapper
        .createObjectNode()
        .put("title", pull.path("title").asString())
        .put("body", pull.path("description").asString())
        .put("baseRefName", "main")
        .put("headRefOid", pull.path("head").asString())
        .put("state", pull.path("state").asString().toUpperCase(Locale.ROOT))
        .toString();
  }
}
