package dev.jagt.orchestrator.stand;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;

class StandStoreTest {

  @TempDir private Path directory;

  @Test
  void listsMergeRequestsInTheOrderTheyWereOpenedPastNine() {
    StandStore store = new StandStore(directory, "http://127.0.0.1:1");
    Stream.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j")
        .forEach(branch -> store.requests().createRequest(branch, "main", branch, ""));

    List<JsonNode> requests = store.requests().allRequests();

    assertThat(requests)
        .extracting(request -> request.path("id").asInt())
        .containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
  }

  @Test
  void awaitsTheReviewerWhenTheAgentAnsweredEveryOpenThreadLast() {
    StandStore store = new StandStore(directory, "http://127.0.0.1:1");
    store.requests().createRequest("a", "main", "a", "");
    store.threads().addThread(1, "greet.sh", 3, "stiff");
    store.threads().reply(1, 1, "agent", "kept as is, the ticket says so");

    assertThat(store.threads().awaitsTheReviewer()).isTrue();
  }

  @Test
  void doesNotAwaitTheReviewerWhileAnOpenThreadHasNoAnswer() {
    StandStore store = new StandStore(directory, "http://127.0.0.1:1");
    store.requests().createRequest("a", "main", "a", "");
    store.threads().addThread(1, "greet.sh", 3, "stiff");

    assertThat(store.threads().awaitsTheReviewer()).isFalse();
  }
}
