package dev.jagt.orchestrator.stand;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Answers the reads of a request whose pipeline is red only in the child of a trigger bridge: the
 * parent lists no failed job, its one failed bridge starts a child pipeline whose script job
 * failed, and one discussion on the request is open.
 */
public class FakeGlab {

  public static final String CHILD_JOB = "child-unit-tests";
  public static final String OPEN_THREAD = "rename the helper";
  public static final String PIPELINE_URL = "https://stand.example/stand/proj/-/pipelines/10";

  /** What the model's recorded turn answers when asked for the request this host serves. */
  public static final String REVIEW_READ =
      """
      {"structured_output":{"exists":true,"failure":"","approved":false,"pipelineStatus":"failed",\
      "pipelineFailure":"%s failed","pipelineUrl":"%s","merged":false,"closed":false,\
      "openedAt":"2026-12-29T00:00:00Z"}}\
      """
          .formatted(CHILD_JOB, PIPELINE_URL);

  private static final String AUTH = "auth";
  private static final String API = "api";
  private static final String USER = "user";
  private static final Pattern ENDPOINT = Pattern.compile("projects/[^/]+(/.*)");

  private final JsonMapper mapper = JsonMapper.builder().build();
  private final Map<String, Supplier<String>> reads =
      Map.ofEntries(
          Map.entry(AUTH, () -> "Logged in to stand.example"),
          Map.entry(USER, () -> mapper.createObjectNode().put("username", "jagt-stand").toString()),
          Map.entry("/merge_requests", () -> list(request())),
          Map.entry("/merge_requests/1", () -> request().toString()),
          Map.entry("/merge_requests/1/approvals", () -> mapper.createObjectNode().toString()),
          Map.entry("/merge_requests/1/discussions", () -> list(discussion())),
          Map.entry("/pipelines", () -> list(pipeline())),
          Map.entry("/pipelines/10/jobs", () -> mapper.createArrayNode().toString()),
          Map.entry("/pipelines/10/bridges", () -> list(bridge())),
          Map.entry("/pipelines/11/jobs", () -> list(job())),
          Map.entry("/jobs/501/trace", () -> "$ ./run-tests\nFAILED test_loan_fine\n"));

  public String run(List<String> args) {
    Supplier<String> read = reads.get(route(args));
    if (read == null) {
      throw new StandFailure("the stand's glab does not answer " + String.join(" ", args));
    }
    return read.get();
  }

  private static String route(List<String> args) {
    if (args.size() < 2 || args.contains("-X")) {
      return "";
    }
    String last = args.getLast();
    Matcher project = ENDPOINT.matcher(last);
    return switch (args.getFirst()) {
      case AUTH -> AUTH;
      case API -> project.matches() ? project.group(1).replaceFirst("\\?.*$", "") : last;
      default -> "";
    };
  }

  private ObjectNode request() {
    return mapper
        .createObjectNode()
        .put("iid", 1)
        .put("state", "opened")
        .put("title", "ABC-42 change")
        .put("sha", "0000000000000000000000000000000000000000")
        .put("web_url", "https://stand.example/stand/proj/-/merge_requests/1");
  }

  private ObjectNode pipeline() {
    return mapper
        .createObjectNode()
        .put("id", 10)
        .put("status", "failed")
        .put("web_url", PIPELINE_URL);
  }

  private ObjectNode bridge() {
    ObjectNode bridge = mapper.createObjectNode().put("name", "child-trigger");
    bridge.put("status", "failed");
    bridge.putObject("downstream_pipeline").put("id", 11).put("project_id", 77);
    return bridge;
  }

  private ObjectNode job() {
    return mapper
        .createObjectNode()
        .put("id", 501)
        .put("name", CHILD_JOB)
        .put("failure_reason", "script_failure");
  }

  private ObjectNode discussion() {
    ObjectNode discussion = mapper.createObjectNode().put("id", "d1");
    ObjectNode note = discussion.putArray("notes").addObject();
    note.put("id", 9).put("body", OPEN_THREAD).put("resolvable", true);
    note.put("resolved", false).put("system", false);
    note.putObject("author").put("username", "stand-reviewer");
    return discussion;
  }

  private String list(ObjectNode only) {
    ArrayNode list = mapper.createArrayNode();
    list.add(only);
    return list.toString();
  }
}
