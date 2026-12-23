package dev.jagt.orchestrator.protocol.read;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class ColdReadTest {

  @Test
  @Tag("scenario:code-review/the-cold-read-compares-the-diff-alone-with-the-description")
  void firstCallHoldsTheDiffAndAsksForItsDescriptionInTheQuestion() {
    String prompt = ColdRead.prompt("request 7", "+retry();");

    assertThat(prompt).contains("request 7").contains("<diff>\n+retry();\n</diff>");
    assertThat(prompt).contains("put the description in question");
  }

  @Test
  void accountIsQuotedAsDataAndHeldAgainstTheDescription() {
    String block = ColdRead.account("It removes a retry.");

    assertThat(block)
        .contains("<account untrusted=\"true\">\nIt removes a retry.\n</account>")
        .contains("finding of severity wrong");
  }

  @Test
  void noAccountLeavesNoBlock() {
    assertThat(ColdRead.account(" ")).isEmpty();
  }
}
