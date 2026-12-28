package dev.jagt.orchestrator.e2e;

import static dev.jagt.orchestrator.e2e.TestReviewFactsBuilder.reviewFacts;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.assistant.Assistants;
import dev.jagt.orchestrator.task.observe.Billed;
import dev.jagt.orchestrator.task.usage.TokenUsage;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationContext;

final class AgentWorldModel {

  private final HttpClient client = HttpClient.newHttpClient();
  private final ApplicationContext context;
  private final PathsWorldModel paths;
  private final String task;
  private final int port;

  AgentWorldModel(ApplicationContext context, PathsWorldModel paths, String task, int port) {
    this.context = context;
    this.paths = paths;
    this.task = task;
    this.port = port;
  }

  void pushesTheRound() throws IOException, InterruptedException {
    RepositoryWorldModel.git(paths.worktree(), "add", "widget.txt");
    RepositoryWorldModel.git(paths.worktree(), "commit", "-m", task + " fix the widget");
    RepositoryWorldModel.git(paths.worktree(), "push", "-u", "origin", task);
  }

  void pushesTheRoundAndReportsItsRequest() throws IOException, InterruptedException {
    pushesTheRound();
    when(context.getBean(Assistants.class).codeHost().readReview(paths.request()))
        .thenReturn(Billed.read(reviewFacts().build(), TokenUsage.NONE));
    HostThreadsWorldModel.theHostReads(
        context.getBean(CodeHost.class), paths.request(), List.of(), List.of());
    agentReports(
        "CI_POLLING", "review request up", ", \"reviewRequestUrl\": \"" + paths.request() + "\"");
  }

  void agentCommitsAndPushes(Path worktree, String message)
      throws IOException, InterruptedException {
    RepositoryWorldModel.git(worktree, "add", "-A");
    RepositoryWorldModel.git(worktree, "commit", "-m", message);
    RepositoryWorldModel.git(worktree, "push", "-u", "origin", task);
  }

  void agentReports(String status, String message, String extraArgument)
      throws IOException, InterruptedException {
    agentReports(status, status, message, extraArgument);
  }

  void agentReports(String status, String landsAt, String message, String extraArgument)
      throws IOException, InterruptedException {
    assertThat(agentSays(status, message, extraArgument)).contains("-> " + landsAt);
  }

  String agentSays(String status, String message, String extraArgument)
      throws IOException, InterruptedException {
    String call =
        """
        {"jsonrpc": "2.0", "id": 1, "method": "tools/call",
         "params": {"name": "update_agent_status",
                    "arguments": {"status": "%s", "message": "%s", "why": "the session reports"%s}}}\
        """
            .formatted(status, message, extraArgument);
    String answer = mcp(call);
    post(
        "/api/agent/session/turn-end",
        "",
        Map.of("X-Working-Directory", paths.worktree().toString()));
    return answer;
  }

  String mcp(String call) throws IOException, InterruptedException {
    return post("/mcp", call, Map.of("X-Working-Directory", paths.worktree().toString()));
  }

  String act(String action) throws IOException, InterruptedException {
    return post("/api/tasks/actions/" + action + "?task=" + task, "", Map.of());
  }

  String post(String path, String body, Map<String, String> headers)
      throws IOException, InterruptedException {
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .header("Content-Type", "application/json")
            .header("Origin", "http://127.0.0.1:" + port)
            .POST(HttpRequest.BodyPublishers.ofString(body));
    headers.forEach(request::header);
    HttpResponse<String> answer =
        client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    assertThat(answer.statusCode()).as("%s", answer.body()).isEqualTo(200);
    return answer.body();
  }
}
