package dev.jagt.orchestrator.eval;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * One prompt with no tool, answered by the text of its result: through the claude CLI, or as one
 * chat completion at {@code orchestrator.opencode.endpoint} when that property is set.
 */
public record ToollessCli(String model) {

  private static final int SUCCESS_CLASS = 2;
  private static final Duration LIMIT = Duration.ofMinutes(10);

  public String answer(String prompt) throws IOException, InterruptedException {
    String endpoint = System.getProperty("orchestrator.opencode.endpoint", "");
    return endpoint.isEmpty() ? claude(prompt) : completion(endpoint, prompt);
  }

  private String completion(String endpoint, String prompt)
      throws IOException, InterruptedException {
    JsonMapper mapper = new JsonMapper();
    ObjectNode body = mapper.createObjectNode().put("model", model).put("temperature", 0);
    body.putArray("messages").addObject().put("role", "user").put("content", prompt);
    String keyEnv = System.getProperty("orchestrator.opencode.apiKeyEnv", "");
    String key = keyEnv.isEmpty() ? "" : Objects.requireNonNullElse(System.getenv(keyEnv), "");
    HttpRequest.Builder request =
        HttpRequest.newBuilder(URI.create(endpoint.replaceAll("/+$", "") + "/chat/completions"))
            .timeout(LIMIT)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString()));
    if (!key.isEmpty()) {
      request.header("Authorization", "Bearer " + key);
    }
    try (HttpClient http = HttpClient.newHttpClient()) {
      HttpResponse<String> response =
          http.send(request.build(), HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() / 100 != SUCCESS_CLASS) {
        throw EvalStalled.because("the reader answered http " + response.statusCode());
      }
      return mapper
          .readTree(response.body())
          .path("choices")
          .path(0)
          .path("message")
          .path("content")
          .asString("");
    }
  }

  private String claude(String prompt) throws IOException, InterruptedException {
    Path home = Files.createTempDirectory("toolless-read-");
    Path out = home.resolve("answer.json");
    try {
      Process process =
          new ProcessBuilder(
                  List.of(
                      "claude",
                      "-p",
                      "--model",
                      model,
                      "--output-format",
                      "json",
                      "--tools",
                      "",
                      "--no-session-persistence",
                      "--disable-slash-commands"))
              .directory(home.toFile())
              .redirectInput(Files.writeString(home.resolve("prompt.md"), prompt, UTF_8).toFile())
              .redirectOutput(out.toFile())
              .redirectError(ProcessBuilder.Redirect.DISCARD)
              .start();
      if (!process.waitFor(LIMIT.toMinutes(), TimeUnit.MINUTES)) {
        process.destroyForcibly();
        throw EvalStalled.because("the reader gave no answer in ten minutes");
      }
      if (process.exitValue() != 0) {
        throw EvalStalled.because("the reader exited " + process.exitValue());
      }
      Map<String, Object> envelope = Yamls.load(Files.readString(out, UTF_8));
      return Yamls.text(envelope.get("result"));
    } finally {
      deleteAll(home);
    }
  }

  private static void deleteAll(Path root) throws IOException {
    try (Stream<Path> paths = Files.walk(root)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(path);
      }
    }
  }
}
