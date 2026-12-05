package dev.jagt.orchestrator.stand.invariant;

@FunctionalInterface
public interface Ancestry {

  boolean descends(String commit, String from);
}
