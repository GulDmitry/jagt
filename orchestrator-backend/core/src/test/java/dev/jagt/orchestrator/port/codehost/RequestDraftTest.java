package dev.jagt.orchestrator.port.codehost;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class RequestDraftTest {

  @Test
  void keepsTheLabelsItIsGiven() {
    var draft = new RequestDraft("task", "main", "Title", "Body", List.of("jagt", "stuck"));

    assertThat(draft.labels()).containsExactly("jagt", "stuck");
  }

  @Test
  void carriesNoLabelsWhereTheShortFormIsUsed() {
    var draft = new RequestDraft("task", "main", "Title", "Body");

    assertThat(draft.labels()).isEmpty();
  }
}
