package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.testing.FakeClock;

record FaultSceneModel(
    FakeClock clock,
    FaultTaskModel task,
    FaultTraceModel trace,
    FaultChecksModel checks,
    FaultWindowModel window,
    FaultDeployModel deploy,
    FaultOutsideModel outside) {}
