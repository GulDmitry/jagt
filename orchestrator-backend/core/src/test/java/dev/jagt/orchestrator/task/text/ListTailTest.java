package dev.jagt.orchestrator.task.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ListTailTest {

  @Test
  void keepsTheLastEntriesWhenTheListIsLonger() {
    assertThat(ListTail.last(List.of("a", "b", "c", "d"), 2)).containsExactly("c", "d");
  }

  @Test
  void keepsAllEntriesWhenTheListIsShorter() {
    assertThat(ListTail.last(List.of("a", "b"), 5)).containsExactly("a", "b");
  }

  @Test
  void keepsNothingForCountZero() {
    assertThat(ListTail.last(List.of("a", "b"), 0)).isEmpty();
  }
}
