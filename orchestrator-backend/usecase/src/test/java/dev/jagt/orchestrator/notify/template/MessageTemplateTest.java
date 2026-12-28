package dev.jagt.orchestrator.notify.template;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MessageTemplateTest {

  @Test
  void fillsPlaceholderWrittenInCamelCase() {
    assertThat(MessageTemplate.fill("{requestTitle}!", Map.of("requestTitle", () -> "Fix login")))
        .isEqualTo("Fix login!");
  }

  @Test
  void leavesAnUnknownPlaceholderAsWritten() {
    assertThat(MessageTemplate.fill("{nope} {body}", Map.of("body", () -> "x")))
        .isEqualTo("{nope} x");
  }

  @Test
  void namesEachUnknownPlaceholderOnce() {
    assertThat(MessageTemplate.unknownIn("{body} {Nope} {Nope} {requestTitl}", List.of("body")))
        .containsExactly("Nope", "requestTitl");
  }

  @Test
  void namesTheTaskPlaceholdersTheTemplateReads() {
    assertThat(MessageTemplate.ofTaskIn("{body} {requestTitle}", List.of("requestTitle", "sha")))
        .containsExactly("requestTitle");
  }
}
