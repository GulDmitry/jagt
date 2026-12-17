package dev.jagt.orchestrator.protocol;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.protocol.debug.RecordTail;
import dev.jagt.orchestrator.protocol.message.PauseOrder;
import dev.jagt.orchestrator.protocol.message.TaskRef;
import org.junit.jupiter.api.Test;

class WireValuesTest {

  @Test
  void readsBlankFieldAsAbsentInEveryMessage() {
    assertThat(WireValues.absent("  ")).isNull();
    assertThat(new TaskRef(" ").taskId()).isNull();
    assertThat(new PauseOrder("", "\t").reason()).isNull();
    assertThat(new RecordTail(" ", null).record()).isNull();
  }

  @Test
  void stripsPaddedFieldInEveryMessage() {
    assertThat(WireValues.absent(" p1 ")).isEqualTo("p1");
    assertThat(new TaskRef(" p1 ").taskId()).isEqualTo("p1");
    assertThat(new PauseOrder(" p1 ", " tired ").taskId()).isEqualTo("p1");
  }

  @Test
  void countsOnlyHttpAndHttpsAsWebLinks() {
    assertThat(WireValues.webLink("https://host/x")).isTrue();
    assertThat(WireValues.webLink("http://host/x")).isTrue();
    assertThat(WireValues.webLink("file:///x")).isFalse();
  }
}
