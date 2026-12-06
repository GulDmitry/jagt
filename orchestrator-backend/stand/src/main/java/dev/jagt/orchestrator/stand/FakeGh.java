package dev.jagt.orchestrator.stand;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;

public class FakeGh {

  private static final String RUNS = "https://stand.example/actions/runs/1";

  private final JsonMapper mapper = JsonMapper.builder().build();
  private final AtomicReference<Runnable> afterPost = new AtomicReference<>(() -> {});
  private final GhRefusal refusal;
  private final GhPulls pulls;
  private final GhApi api;

  public FakeGh(StandStore store) {
    this.refusal = new GhRefusal(store);
    this.pulls = new GhPulls(store, refusal);
    this.api = new GhApi(store, refusal, afterPost);
  }

  public void afterPost(Runnable hook) {
    afterPost.set(hook);
  }

  public String run(List<String> args) {
    String group = args.isEmpty() ? "" : args.getFirst();
    return switch (group) {
      case "pr" -> pulls.pr(args);
      case "run" -> runs(args);
      case "api" -> api.api(args);
      case "auth" -> "Logged in to stand.example";
      case null, default -> throw refusal.refuse(args);
    };
  }

  private String runs(List<String> args) {
    if (args.size() < 2 || !"list".equals(args.get(1))) {
      throw refusal.refuse(args);
    }
    if (!args.contains("--commit")) {
      return "[]";
    }
    ArrayNode list = mapper.createArrayNode();
    list.addObject().put("status", "completed").put("conclusion", "success").put("url", RUNS);
    return list.toString();
  }
}
