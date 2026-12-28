package dev.jagt.orchestrator.startup.instance;

import dev.jagt.orchestrator.port.host.Problem;
import dev.jagt.orchestrator.port.host.StartupCheck;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * What would make two instances share something one can change for the other: a copy's files and
 * host, any instance's repository. Each part says its own problems.
 */
@Component
@RequiredArgsConstructor
public class InstanceCheck implements StartupCheck {

  private final FilesRefusals files;
  private final HostRefusals host;
  private final RepositoryLocks locks;

  @Override
  public List<Problem> problems() {
    return Stream.of(files.problems(), host.problems(), locks.problems())
        .flatMap(List::stream)
        .toList();
  }

  @Override
  public boolean machine() {
    return false;
  }
}
