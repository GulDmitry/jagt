package dev.jagt.orchestrator.startup.role;

import dev.jagt.orchestrator.config.MasterCases;
import dev.jagt.orchestrator.config.MasterMove;
import dev.jagt.orchestrator.config.role.CaseBook;
import dev.jagt.orchestrator.config.role.brief.SessionCases;
import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import dev.jagt.orchestrator.service.ConfigService;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A verb no Master case names is never pressed, a step no session case sets off by the Master is
 * never relayed by it, and a Master case naming anything but a verb allows nothing. Read only where
 * a configuration exists and runs the Master: without one no Master moves, and its absence is the
 * configuration's own problem.
 */
@Component
@RequiredArgsConstructor
public class MasterCaseCheck implements StartupCheck {

  private final MasterCases cases;
  private final SessionCases sessionCases;
  private final ConfigService config;

  @Override
  public List<Problem> problems() {
    if (!config.fileExists() || !config.load().arbiter().running()) {
      return List.of();
    }
    return Stream.concat(
            cases.book().problems(MasterMove.pressed(), MasterCases.FILE, List.of()).stream(),
            sessionCases
                .book()
                .unnamed(MasterMove.relayed(), CaseBook.StepInitiator.MASTER)
                .stream()
                .map(step ->
                    new Problem(
                        SessionCases.FILE,
                        SessionCases.FILE
                            + ": no case by master sends the"
                            + " Master's move '"
                            + step
                            + "' — add one, or the Master never makes it")))
        .toList();
  }

  @Override
  public boolean machine() {
    return false;
  }
}
