package dev.jagt.orchestrator.command.master;

import dev.jagt.orchestrator.command.GlobalCommand;
import dev.jagt.orchestrator.service.master.ActStops;
import dev.jagt.orchestrator.service.master.HandedRights;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ActCommand implements GlobalCommand {

  private final ActStops actStops;
  private final HandedRights rights;

  @Override
  public String id() {
    return "act";
  }

  @Override
  public int rank() {
    return 185;
  }

  @Override
  public String hint() {
    return "give the Master back its stopped buttons, or one right of `mine` for one task";
  }

  @Override
  public List<String> usage() {
    return List.of("act [<task> <right>]", "back");
  }

  @Override
  public Optional<String> whyNotTheArbiter() {
    return Optional.of("a brake or a right the human holds is not the Master's to give itself");
  }

  @Override
  public String run(String tail) {
    if (!tail.isBlank()) {
      return rights.run(tail);
    }
    return actStops.lift()
        ? "act restored: the Master presses again where `roles.master.mode` is act"
        : "act was not stopped";
  }
}
