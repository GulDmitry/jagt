package dev.jagt.orchestrator.port.terminal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

class TerminalDriverTest {

  @Test
  void aTerminalDriverIsPresentUnlessItSaysNone() {
    TerminalDriver driver = mock(TerminalDriver.class, CALLS_REAL_METHODS);

    assertThat(driver.present()).isTrue();
  }
}
