package dev.jagt.orchestrator.job.review;

/** A reminder is told again each hour, so its key holds the hour it was told in. */
public record JobToldModel(String task, String point, int version, long reminderHour) {

  static final long FIRST_TELLING = -1;
}
