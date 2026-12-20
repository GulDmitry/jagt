package dev.jagt.orchestrator.port.codehost;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class OpenThreadsTest {

  @Test
  void listsTheTwentyOldestThreadsAndCountsAllWhereThereAreMore() {
    List<String> unresolved =
        List.of(
            "t1", "t2", "t3", "t4", "t5", "t6", "t7", "t8", "t9", "t10", "t11", "t12", "t13", "t14",
            "t15", "t16", "t17", "t18", "t19", "t20", "t21", "t22");

    OpenThreads open = OpenThreads.of(List.of("n1"), unresolved, "bot");

    assertThat(open.threads()).hasSize(20).startsWith("t1", "t2").endsWith("t19", "t20");
    assertThat(open.total()).isEqualTo(22);
    assertThat(open.omitted()).isEqualTo(2);
  }

  @Test
  void leavesNoThreadOutWhereTheyAreFewerThanTheCap() {
    OpenThreads open = OpenThreads.of(List.of(), List.of("t1", "t2"), "");

    assertThat(open.threads()).containsExactly("t1", "t2");
    assertThat(open.omitted()).isZero();
  }
}
