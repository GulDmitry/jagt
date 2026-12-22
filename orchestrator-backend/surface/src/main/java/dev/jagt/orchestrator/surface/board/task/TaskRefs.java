package dev.jagt.orchestrator.surface.board.task;

import dev.jagt.orchestrator.service.StateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Names the task a verb acted on from the id or alias the human gave. */
@Component
@RequiredArgsConstructor
public class TaskRefs {

  private final StateService state;

  public Ref of(String idOrAlias) {
    String key = state.canonicalTaskId(idOrAlias);
    String alias = state.task(key).map(task -> task.ticket().alias()).orElse(null);
    return new Ref(key, alias == null ? "" : alias);
  }

  /** The task as a log row and a toast name it; the alias is empty when it has none. */
  public record Ref(String task, String alias) {

    public static Ref none() {
      return new Ref("", "");
    }
  }
}
