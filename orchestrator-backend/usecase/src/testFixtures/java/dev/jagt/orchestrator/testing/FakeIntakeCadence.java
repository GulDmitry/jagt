package dev.jagt.orchestrator.testing;

import dev.jagt.orchestrator.service.IntakeCadence;

public record FakeIntakeCadence(int everyMinutes) implements IntakeCadence {}
