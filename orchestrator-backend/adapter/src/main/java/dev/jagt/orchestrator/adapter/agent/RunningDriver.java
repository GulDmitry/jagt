package dev.jagt.orchestrator.adapter.agent;

import dev.jagt.orchestrator.port.agent.CliDriver;

/** The driver of the CLI {@code orchestrator.agent.cli} runs; absent where the CLI has none. */
public record RunningDriver(CliDriver driver) {}
