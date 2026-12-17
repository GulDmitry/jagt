package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.job.conflict.ConflictWatchModel;
import dev.jagt.orchestrator.job.session.AliveStamp;
import dev.jagt.orchestrator.job.session.RestartAskJob;
import dev.jagt.orchestrator.job.verdict.MasterReviewJob;
import dev.jagt.orchestrator.notify.PointWatch;
import dev.jagt.orchestrator.service.StateService;

record JobJobsModel(
    AutoReviewScheduler review,
    YourMoveJob yourMove,
    PointWatch points,
    RestartAskJob restartAsk,
    AliveStamp alive,
    MasterReviewJob master,
    ConflictWatchModel conflicts,
    StateService state) {}
