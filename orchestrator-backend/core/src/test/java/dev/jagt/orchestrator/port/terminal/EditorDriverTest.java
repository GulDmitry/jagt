package dev.jagt.orchestrator.port.terminal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

class EditorDriverTest {

  @Test
  void anEditorDriverIsPresentUnlessItSaysNone() {
    EditorDriver driver = mock(EditorDriver.class, CALLS_REAL_METHODS);

    assertThat(driver.present()).isTrue();
  }
}
