package dev.jagt.orchestrator.job.fault;

import dev.jagt.orchestrator.flow.Generation;
import dev.jagt.orchestrator.port.assistant.Answer;
import dev.jagt.orchestrator.task.review.ReviewFacts;

record FaultReadModel(Answer<ReviewFacts> facts, String tip, Generation at) {}
