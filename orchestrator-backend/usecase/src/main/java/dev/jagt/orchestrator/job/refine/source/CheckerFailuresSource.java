package dev.jagt.orchestrator.job.refine.source;

import dev.jagt.orchestrator.job.checker.CheckerRecords;
import dev.jagt.orchestrator.job.checker.wiring.CheckerLedgers;
import dev.jagt.orchestrator.service.role.RoleKits;
import dev.jagt.orchestrator.task.acceptance.AcceptanceEnding;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The checks that ended not met or failed, from each checker role's results record. */
@Component
@RequiredArgsConstructor
class CheckerFailuresSource implements RefineSource {

  private static final Set<AcceptanceEnding> FAILURES =
      Set.of(AcceptanceEnding.NOT_MET, AcceptanceEnding.FAILED);

  private final RoleKits kits;
  private final CheckerLedgers ledgers;

  @Override
  public String id() {
    return "checker-failures";
  }

  @Override
  public List<RefineItem> since(long cursor) {
    return kits.all().stream()
        .flatMap(kit ->
            ledgers.records(kit.definition().id()).entries().entrySet().stream()
                .filter(result ->
                    FAILURES.contains(result.getValue().ending())
                        && result.getValue().at() > cursor)
                .map(result -> item(kit.definition().id(), result)))
        .sorted(Comparator.comparingLong(RefineItem::at))
        .toList();
  }

  private RefineItem item(String role, Map.Entry<String, CheckerRecords.Entry> result) {
    return new RefineItem(
        id(), result.getValue().at(), result.getKey(), role + " " + result.getValue().ending(), "");
  }
}
