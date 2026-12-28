package dev.jagt.orchestrator.service.master;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.port.assistant.ReadVerbs;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class MasterPromptsToolsTest {

  private final String shared =
      MasterPrompts.shared("judge hard", "never commit unasked", false, new TicketReach(true, ""));

  @Test
  @Tag("scenario:master/what-a-role-may-call")
  void briefNamesExactlyTheProgramsTheReadTableAllows() {
    int from = shared.indexOf(MasterPrompts.TOOLS_LEAD) + MasterPrompts.TOOLS_LEAD.length();
    int to = shared.indexOf(MasterPrompts.TOOLS_TAIL, from);

    List<String> named = Arrays.asList(shared.substring(from, to).split(", "));

    assertThat(named).containsExactlyInAnyOrderElementsOf(ReadVerbs.programs());
  }

  @Test
  @Tag("scenario:master/what-a-role-may-call")
  void briefDoesNotForbidProgramsTheReadTableAllows() {
    assertThat(shared).doesNotContain("no `cd`, cat, ls or find");
  }
}
