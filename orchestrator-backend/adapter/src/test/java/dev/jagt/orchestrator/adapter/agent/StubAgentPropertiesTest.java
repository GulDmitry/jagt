package dev.jagt.orchestrator.adapter.agent;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StubAgentPropertiesTest {

  @Test
  void treatsBlankScriptAsNoneAndStripsAnyOther() {
    assertThat(new StubAgentProperties("  ").script()).isNull();
    assertThat(new StubAgentProperties(" /s/run.sh ").script()).isEqualTo("/s/run.sh");
  }
}
