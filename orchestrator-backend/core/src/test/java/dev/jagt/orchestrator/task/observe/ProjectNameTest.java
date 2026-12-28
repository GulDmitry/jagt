package dev.jagt.orchestrator.task.observe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ProjectNameTest {

  @Test
  void keepsTheNameItWasGiven() {
    assertThat(new ProjectName("api").value()).isEqualTo("api");
  }

  @Test
  void refusesBlankName() {
    assertThatThrownBy(() -> new ProjectName(" ")).isInstanceOf(IllegalArgumentException.class);
  }
}
