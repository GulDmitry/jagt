package dev.jagt.orchestrator.port.codehost;

import dev.jagt.orchestrator.task.observe.JobName;

/**
 * A deploy job green in a pipeline, a child pipeline included: its name, its host id, the pipeline
 * it ran in and the commit that pipeline holds the deployed sha on.
 */
public record DeployJob(JobName name, long id, CommitPipeline pipeline, String commit) {}
