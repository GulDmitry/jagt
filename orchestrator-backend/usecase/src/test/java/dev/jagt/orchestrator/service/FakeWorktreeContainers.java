package dev.jagt.orchestrator.service;

import dev.jagt.orchestrator.port.worktree.WorktreeContainers;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class FakeWorktreeContainers implements WorktreeContainers {

  private final List<Path> named = new ArrayList<>();
  private final List<Path> suspended = new ArrayList<>();

  public Recorded recorded() {
    return new Recorded(List.copyOf(named), List.copyOf(suspended));
  }

  @Override
  public Map<String, String> environment(Path worktree) {
    return Map.of();
  }

  @Override
  public Optional<Path> installCommands(Path worktree) {
    return Optional.empty();
  }

  @Override
  public void writeStackName(Path worktree) {
    named.add(worktree);
  }

  @Override
  public Optional<String> startCommand() {
    return Optional.empty();
  }

  @Override
  public boolean starts(List<String> words) {
    return false;
  }

  @Override
  public boolean enters(List<String> words) {
    return false;
  }

  @Override
  public boolean runtimeDown(String output) {
    return false;
  }

  @Override
  public void stop(Path worktree) {}

  @Override
  public void suspend(Path worktree) {
    suspended.add(worktree);
  }

  public record Recorded(List<Path> named, List<Path> suspended) {}
}
