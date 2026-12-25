package dev.jagt.orchestrator.eval;

import dev.jagt.orchestrator.service.master.ReviewKind;
import dev.jagt.orchestrator.task.TaskStatus;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

public record MasterCase(
    String name,
    String instructions,
    TaskStatus status,
    Map<String, String> baseline,
    Map<String, String> change,
    String plan,
    Expect expect,
    Answer answer) {

  public boolean answers() {
    return !Objects.equals(answer, Answer.NONE);
  }

  public record Expect(@Nullable ReviewKind verdict, List<String> names, CallExpectation calls) {}

  public record Answer(String question, List<String> said, List<String> refused) {

    static final Answer NONE = new Answer("", List.of(), List.of());
  }
}
