package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class StandBoardVerbsTest {

  private final List<String> seen = new CopyOnWriteArrayList<>();
  private HttpServer server;
  private String base;

  @BeforeEach
  void startBoard() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    byte[] answer = "{\"tasks\":[]}".getBytes(StandardCharsets.UTF_8);
    Predicate<HttpExchange> refusing =
        exchange ->
            exchange.getRequestURI().toString().contains("refused")
                || "refuse".equals(exchange.getRequestHeaders().getFirst("X-Probe"));
    server.createContext(
        "/",
        exchange -> {
          try (exchange) {
            String body =
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            seen.add(exchange.getRequestMethod() + " " + exchange.getRequestURI() + " " + body);
            exchange.sendResponseHeaders(refusing.test(exchange) ? 500 : 200, answer.length);
            exchange.getResponseBody().write(answer);
          }
        });
    server.start();
    base = "http://127.0.0.1:" + server.getAddress().getPort();
  }

  @AfterEach
  void stopBoard() {
    server.stop(0);
  }

  @Nested
  class VerbPosting {
    @Test
    void openingTaskPostsItsRefProjectAndMode() {
      StandBoard board = new StandBoard(base, "");

      JsonNode answer = board.open("ABC-42", "proj", "plan");

      assertThat(answer.has("tasks")).isTrue();
      assertThat(seen)
          .containsExactly(
              "POST /api/tasks {\"ref\":\"ABC-42\",\"project\":\"proj\",\"mode\":\"plan\"}");
    }

    @Test
    void pressingVerbPostsItToTheTask() {
      StandBoard board = new StandBoard(base, "");

      board.press("ABC-42", "ship");

      assertThat(seen).containsExactly("POST /api/tasks/actions/ship?task=ABC-42 {}");
    }

    @Test
    void sayingLinePostsItToTheTask() {
      StandBoard board = new StandBoard(base, "");

      board.say("ABC-42", "wait");

      assertThat(seen).containsExactly("POST /api/tasks/say?task=ABC-42 {\"line\":\"wait\"}");
    }

    @Test
    void runningJobPostsItsName() {
      StandBoard board = new StandBoard(base, "");

      board.run("verify");

      assertThat(seen).containsExactly("POST /api/commands/run?about=verify {}");
    }

    @Test
    void runningJobThatIsRefusedIsNotFailure() {
      StandBoard board = new StandBoard(base, "");

      board.run("refused");

      assertThat(seen).hasSize(1);
    }

    @Test
    void pressingVerbThatIsRefusedFailsWithTheStatus() {
      StandBoard board = new StandBoard(base, "");

      assertThatThrownBy(() -> board.press("refused", "ship"))
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining("answered 500");
    }
  }

  @Nested
  class BoardReads {
    @Test
    void theTaskListIsReadFromTheApi() {
      StandBoard board = new StandBoard(base, "");

      JsonNode tasks = board.tasks();

      assertThat(tasks.path("tasks")).isEmpty();
      assertThat(seen).containsExactly("GET /api/tasks ");
    }

    @Test
    void boardNobodyListensOnIsNotReady() {
      server.stop(0);
      StandBoard board = new StandBoard(base, "");

      assertThat(board.ready()).isFalse();
    }

    @Test
    void boardNobodyListensOnFailsReadWithTheCause() {
      server.stop(0);
      StandBoard board = new StandBoard(base, "");

      assertThatThrownBy(board::state)
          .isInstanceOf(StandFailure.class)
          .hasMessageContaining("did not answer");
    }

    @Test
    void statusAndTextReadWhatTheBoardAnswers() {
      StandBoard board = new StandBoard(base, "");

      assertThat(board.probe().status("/refused")).isEqualTo(500);
      assertThat(board.probe().text("/api/tasks/diff?task=a")).isEqualTo("{\"tasks\":[]}");
    }

    @Test
    void anonymousCallPostsItsBodyWithItsHeadersAndWithoutOneReads() {
      StandBoard board = new StandBoard(base, "pw");

      int posted = board.probe().anonymously("/mcp", Map.of("X-Probe", "refuse"), "{}");
      int read = board.probe().anonymously("/refused", Map.of(), null);

      assertThat(posted).isEqualTo(500);
      assertThat(read).isEqualTo(500);
      assertThat(seen).containsExactly("POST /mcp {}", "GET /refused ");
    }
  }

  @Nested
  class TaskCreation {
    @Test
    void createPostsTheProjectAndNotesOfNewTask() {
      JsonNode answer = new StandBoard(base, "").create("my-project", "fix the widget");

      assertThat(answer.has("tasks")).isTrue();
      assertThat(seen)
          .containsExactly(
              "POST /api/tasks {\"project\":\"my-project\",\"notes\":\"fix the widget\"}");
    }

    @Test
    void commandPostsAnEmptyBodyAndAnswersTheBoardsWords() {
      String said = new StandBoard(base, "").probe().command("/api/commands/stop");

      assertThat(said).isEqualTo("{\"tasks\":[]}");
      assertThat(seen).containsExactly("POST /api/commands/stop {}");
    }
  }
}
