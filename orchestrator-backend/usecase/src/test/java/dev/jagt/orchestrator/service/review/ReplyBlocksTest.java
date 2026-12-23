package dev.jagt.orchestrator.service.review;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ReplyBlocksTest {

  @Test
  void numberDropsTheDriversPrefix() {
    assertThat(ReplyBlocks.number("issue-30")).isEqualTo("30");
    assertThat(ReplyBlocks.number("21")).isEqualTo("21");
  }
}
