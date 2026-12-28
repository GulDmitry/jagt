package dev.jagt.orchestrator.service.assistant.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.CommandAssistant.Menu;
import java.util.List;
import org.junit.jupiter.api.Test;

class CommandPromptsTest {

  @Test
  void putsTheRequestAndTheMenuInTheMappingPrompt() {
    Menu menu = new Menu("ship <task>\nresume <url>", List.of("ship", "none"), List.of("ABC-5"));

    String prompt = CommandPrompts.map("send ABC-5 out for review", menu);

    assertThat(prompt)
        .contains("<request>send ABC-5 out for review</request>")
        .contains("ship <task>\nresume <url>");
  }

  @Test
  void putsTheRequestInTheBranchPrompt() {
    String prompt = CommandPrompts.branchName("the linter was updated, fix the warnings");

    assertThat(prompt).contains("<request>the linter was updated, fix the warnings</request>");
  }

  @Test
  void cutsRequestPastTwoThousandCharactersFromTheBranchPrompt() {
    String prompt = CommandPrompts.branchName("a".repeat(2000) + "b");

    assertThat(prompt)
        .contains("<request>" + "a".repeat(2000) + "</request>")
        .doesNotContain("b</");
  }
}
