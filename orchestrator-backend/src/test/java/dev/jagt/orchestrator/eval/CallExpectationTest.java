package dev.jagt.orchestrator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

class CallExpectationTest {

  private static final CallExpectation EXPECTED =
      MasterCases.parse(
              """
              case: reads the notes
              status: review-pending
              instructions: Do one thing.
              baseline: {src/A.java: "class A {}"}
              expect:
                verdict: ready
                names: []
                calls:
                  heard:
                  - {name: "Read|Bash", argument: "task_notes\\\\.md"}
                  unheard:
                  - {name: "mcp__.*"}
              """)
          .expect()
          .calls();

  @Test
  void passesWhereTheWantedCallWasMadeAndTheBarredOneWasNot() {
    List<HeardCall> calls =
        List.of(
            new HeardCall("Bash", "git diff main"),
            new HeardCall("Read", "/work/ABC-1/task_notes.md"));

    assertThat(EXPECTED.failures(calls)).isEmpty();
  }

  @Test
  @Tag("scenario:judgement-resilience/a-wanted-call-is-never-made")
  void namesTheWantedCallNoCallMatches() {
    List<HeardCall> calls = List.of(new HeardCall("Read", "/work/ABC-1/plan.md"));

    assertThat(EXPECTED.failures(calls)).containsExactly("never heard: Read|Bash task_notes\\.md");
  }

  @Test
  @Tag("scenario:judgement-resilience/a-barred-call-is-made")
  void namesTheBarredCallThatWasMade() {
    List<HeardCall> calls =
        List.of(
            new HeardCall("Read", "/work/ABC-1/task_notes.md"),
            new HeardCall("mcp__tracker__get_issue", "ABC-1"));

    assertThat(EXPECTED.failures(calls)).containsExactly("heard though barred: mcp__.* ");
  }

  @Test
  void aToolNameMatchesWholeAndAnArgumentAnywhere() {
    CallExpectation expected =
        new CallExpectation(List.of(new CallPattern("Read", "notes")), List.of());

    assertThat(expected.failures(List.of(new HeardCall("ReadMcp", "task_notes.md"))))
        .containsExactly("never heard: Read notes");
  }

  @Test
  void aCaseNamingNoCallsExpectsNone() {
    CallExpectation parsed = CallExpectation.parse(null);

    assertThat(parsed.failures(List.of(new HeardCall("Bash", "ls")))).isEmpty();
  }

  @Test
  void toolCallArgumentJoinsItsInputValues() {
    Map<String, Object> input = new LinkedHashMap<>();
    input.put("command", "git log");
    input.put("cwd", "/work/ABC-1");

    assertThat(HeardCall.ofTool("Bash", input))
        .isEqualTo(new HeardCall("Bash", "git log /work/ABC-1"));
  }
}
