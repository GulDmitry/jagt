package dev.jagt.orchestrator.port.worktree;

@FunctionalInterface
public interface LineDiff {

  LineChange between(String earlier, String later);
}
