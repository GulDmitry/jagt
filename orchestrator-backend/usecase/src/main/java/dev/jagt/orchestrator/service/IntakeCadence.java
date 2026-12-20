package dev.jagt.orchestrator.service;

/** How often the tracker intake polls, as configured now. */
@FunctionalInterface
public interface IntakeCadence {

  int everyMinutes();
}
