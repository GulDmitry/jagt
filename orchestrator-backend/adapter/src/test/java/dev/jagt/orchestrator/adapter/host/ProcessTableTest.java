package dev.jagt.orchestrator.adapter.host;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ProcessTableTest {

  @Test
  void asksForTheChildrenOfTheGivenProcess() {
    assertThat(ProcessTable.childrenOf("4242")).isEqualTo(List.of("pgrep", "-P", "4242"));
  }
}
