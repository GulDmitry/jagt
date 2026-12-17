package dev.jagt.orchestrator.stand;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

public final class StandBoard {

  private static final Duration OPENING = Duration.ofMinutes(10);

  private final ObjectMapper mapper = JsonMapper.builder().build();
  private final String base;
  private final String password;
  private final BoardSession session;

  public StandBoard(int port) {
    this("http://127.0.0.1:" + port, "");
  }

  public StandBoard(String base, String password) {
    this.base = base;
    this.password = password;
    this.session = new BoardSession(base, password);
  }

  public StandBoard at(int port) {
    return new StandBoard("http://127.0.0.1:" + port, password);
  }

  public boolean ready() {
    try {
      return session
              .send(
                  HttpRequest.newBuilder(URI.create(base + "/state"))
                      .timeout(BoardSession.READING)
                      .GET())
              .statusCode()
          == 200;
    } catch (StandFailure _) {
      return false;
    }
  }

  public BoardProbe probe() {
    return new BoardProbe(session);
  }

  public JsonNode open(String ref, String project, @Nullable String mode) {
    String body =
        mapper
            .createObjectNode()
            .put("ref", ref)
            .put("project", project)
            .put("mode", mode)
            .toString();
    return session.post("/api/tasks", body, OPENING);
  }

  public JsonNode press(String task, String verb) {
    return session.post("/api/tasks/actions/" + verb + "?task=" + task, "{}", BoardSession.READING);
  }

  public boolean run(String job) {
    try {
      session.post("/api/commands/run?about=" + job, "{}", BoardSession.READING);
      return true;
    } catch (StandFailure _) {
      return false;
    }
  }

  public JsonNode say(String task, String line) {
    return session.post(
        "/api/tasks/say?task=" + task,
        mapper.createObjectNode().put("line", line).toString(),
        BoardSession.READING);
  }

  public JsonNode create(String project, String notes) {
    String body = mapper.createObjectNode().put("project", project).put("notes", notes).toString();
    return session.post("/api/tasks", body, OPENING);
  }

  public JsonNode state() {
    return session.get("/state");
  }

  public JsonNode tasks() {
    return session.get("/api/tasks");
  }
}
