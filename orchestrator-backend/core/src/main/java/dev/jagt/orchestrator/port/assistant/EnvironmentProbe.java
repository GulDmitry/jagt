package dev.jagt.orchestrator.port.assistant;

/**
 * Whether an environment is up: a plain GET of its address answered with anything but a server
 * fault.
 */
@FunctionalInterface
public interface EnvironmentProbe {

  boolean answers(String url);
}
