package dev.jagt.orchestrator.service.master;

import dev.jagt.orchestrator.flow.view.Refusal;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.StateService;
import dev.jagt.orchestrator.task.TaskState;
import dev.jagt.orchestrator.task.master.MasterRight;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * The rights {@code roles.master.mine} keeps for the human, handed to the Master on one task or
 * taken back; the list in the config is never touched.
 */
@Service
@RequiredArgsConstructor
public class HandedRights {

  private static final String BACK = "back";

  private final StateService stateService;
  private final ConfigService configService;

  /** {@code tail} is {@code <task> <right>}, then {@code back} to take the right back. */
  public String run(String tail) {
    List<String> words =
        Arrays.stream(tail.strip().split("\\s+")).filter(w -> !w.isEmpty()).toList();
    boolean back = words.size() == 3 && BACK.equals(words.get(2));
    if (words.size() != 2 && !back) {
      throw Refusal.byState(
          "Name a task and a right: act <task> <right>, then `back` to take it back.");
    }
    String id = stateService.canonicalTaskId(words.get(0));
    TaskState task =
        stateService.task(id).orElseThrow(() -> Refusal.byState("No task " + words.get(0) + "."));
    MasterRight right =
        MasterRight.of(words.get(1))
            .filter(handable -> MasterRight.handable().contains(handable))
            .orElseThrow(() ->
                Refusal.byState(
                    words.get(1)
                        + " is not handed per task; the rights that are: "
                        + String.join(
                            ", ", MasterRight.handable().stream().map(MasterRight::id).toList())
                        + "."));
    if (!back && !configService.load().arbiter().profile().keeps(right.id())) {
      throw Refusal.byState("The Master already holds " + right.id() + ": mine does not keep it.");
    }
    stateService.reduce(
        id, (reducer, current) -> reducer.standIn().arbiterHanded(current, right.id(), !back));
    return back
        ? right.id() + " on " + task.ticket().alias() + " is yours again."
        : right.id() + " on " + task.ticket().alias() + " is the Master's.";
  }
}
