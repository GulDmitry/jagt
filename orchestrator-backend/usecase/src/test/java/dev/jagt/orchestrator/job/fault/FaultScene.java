package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.testing.FakeClock;

record FaultScene(
    FakeClock clock,
    FaultTask task,
    FaultTrace trace,
    FaultChecks checks,
    FaultWindow window,
    FaultDeploy deploy,
    FaultOutside outside) {}
