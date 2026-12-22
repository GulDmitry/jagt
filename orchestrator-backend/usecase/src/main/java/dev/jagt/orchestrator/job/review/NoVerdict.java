package dev.jagt.orchestrator.job.review;

import dev.jagt.orchestrator.port.reach.CredentialRejection;
import dev.jagt.orchestrator.service.plan.BuildToolCrash;
import dev.jagt.orchestrator.task.plan.Probe;

/** A failed run whose output says the tool refused or crashed: it holds no verdict on the tree. */
final class NoVerdict {

  private NoVerdict() {}

  static boolean in(String output) {
    return CredentialRejection.inBuildLog(output) || BuildToolCrash.in(output);
  }

  static boolean in(Probe probe) {
    return probe.excerpt() != null && in(probe.excerpt());
  }

  /** {@code subject}, with the tool's exception where the output holds one. */
  static String named(String subject, String output) {
    return BuildToolCrash.error(output).map(error -> subject + ": " + error).orElse(subject);
  }

  static String named(Probe probe) {
    return probe.excerpt() == null ? probe.toString() : named(probe.toString(), probe.excerpt());
  }
}
