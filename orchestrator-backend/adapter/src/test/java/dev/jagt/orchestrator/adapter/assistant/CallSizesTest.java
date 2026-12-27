package dev.jagt.orchestrator.adapter.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class CallSizesTest {

  @Test
  void sizesThePromptBeforeTheFlagAndThePrefixAfterItsFlag() {
    CallSizes sizes =
        CallSizes.of(List.of("claude", "abcde", "-p", "--append-system-prompt", "xyz"), () -> 0);

    assertThat(sizes.prompt()).isEqualTo(8);
    assertThat(sizes.prefix()).isEqualTo(3);
  }

  @Test
  void sizesNoPromptWhereTheFlagIsFirst() {
    CallSizes sizes = CallSizes.of(List.of("-p", "abcde"), () -> 0);

    assertThat(sizes.prompt()).isZero();
  }

  @Test
  void sizesNoPrefixWhereItsFlagIsLast() {
    CallSizes sizes = CallSizes.of(List.of("claude", "--append-system-prompt"), () -> 0);

    assertThat(sizes.prefix()).isZero();
  }

  @Test
  void sizesThePrefixWhereItsFlagIsFirst() {
    CallSizes sizes = CallSizes.of(List.of("--append-system-prompt", "wxyz"), () -> 0);

    assertThat(sizes.prefix()).isEqualTo(4);
    assertThat(sizes.prompt()).isEqualTo(4);
  }
}
