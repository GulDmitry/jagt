package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.testing.FakeHeldProcess;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.Nullable;

public class IssuedCommandsModel {

  private static final int ONE_COMMAND = 1;

  private final List<List<String>> issued = new ArrayList<>();
  private final List<@Nullable Path> directories = new ArrayList<>();
  private final List<FakeHeldProcess> held = new ArrayList<>();

  public List<List<String>> issued() {
    return issued;
  }

  public List<List<String>> issuedContaining(String... parts) {
    return issued.stream().filter(command -> command.containsAll(List.of(parts))).toList();
  }

  public List<String> command() {
    if (issued.size() != ONE_COMMAND) {
      throw new AssertionError("expected one command, ran " + issued.size());
    }
    return issued.getFirst();
  }

  public List<@Nullable Path> directories() {
    return directories;
  }

  protected final List<List<String>> remember(@Nullable Path workingDir, List<String> command) {
    directories.add(workingDir);
    return remember(command);
  }

  protected final List<List<String>> remember(List<String> command) {
    List<List<String>> earlier = List.copyOf(issued);
    issued.add(command);
    return earlier;
  }

  public boolean heldAlive() {
    return held.stream().anyMatch(FakeHeldProcess::isAlive);
  }

  public final Process runDetached(@Nullable Path workingDir, List<String> command) {
    remember(command);
    FakeHeldProcess launched = new FakeHeldProcess();
    held.add(launched);
    return launched;
  }
}
