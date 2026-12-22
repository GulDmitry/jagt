package dev.jagt.orchestrator.surface.mcp.refusal;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import dev.jagt.orchestrator.testing.FakeLogCapture;
import java.io.IOException;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.mock.web.MockHttpServletRequest;
import tools.jackson.databind.json.JsonMapper;

class McpFailuresTest {

  private final McpFailures failures = new McpFailures(new JsonMapper());
  private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/state");

  @Test
  void logsNoErrorWhereTheClientDisconnectedMidResponse() {
    try (FakeLogCapture log = new FakeLogCapture(McpFailures.class)) {
      var answered =
          failures.unexpected(
              new HttpMessageNotWritableException(
                  "Could not write JSON", new IOException("Broken pipe")),
              request);

      assertThat(answered).isNull();
      assertThat(log.events())
          .filteredOn(event -> event.getLevel().isGreaterOrEqual(Level.WARN))
          .isEmpty();
    }
  }

  @Test
  void logsErrorWithItsCauseAndAnswersServerFailureForAnotherUnexpectedFailure() {
    try (FakeLogCapture log = new FakeLogCapture(McpFailures.class)) {
      var answered = failures.unexpected(new IllegalStateException("state is broken"), request);

      assertThat(Objects.requireNonNull(answered).getStatusCode())
          .isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
      assertThat(log.events()).hasSize(1);
      assertThat(log.events().getFirst().getLevel()).isEqualTo(Level.ERROR);
      assertThat(log.events().getFirst().getFormattedMessage()).isEqualTo("state read failed");
      assertThat(log.events().getFirst().getKeyValuePairs())
          .extracting(pair -> pair.key + "=" + pair.value)
          .contains("cause=java.lang.IllegalStateException: state is broken");
    }
  }
}
