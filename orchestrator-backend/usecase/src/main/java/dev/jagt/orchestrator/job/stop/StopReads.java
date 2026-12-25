package dev.jagt.orchestrator.job.stop;

import dev.jagt.orchestrator.flow.deploy.Pipeline;
import dev.jagt.orchestrator.service.round.RoundReading;
import dev.jagt.orchestrator.service.round.RoundRecord;
import dev.jagt.orchestrator.service.stop.StopEndings;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Reads a stopped task's checks to end the stop an outside condition set; it changes nothing else
 * of the task.
 */
@Service
@Slf4j
@RequiredArgsConstructor
class StopReads {

  private final RoundReading reading;
  private final StopEndings endings;
  private final RoundRecord record;

  void probe(String taskId) {
    switch (reading.read(taskId)) {
      case null -> throw new IllegalArgumentException("reading.read");
      case RoundReading.Round round -> {
        record.recordListed(taskId, round.facts(), round.tip(), round.readAt());
        Pipeline pipeline = Pipeline.of(round.facts().pipeline().status());
        endings
            .endOnRead(taskId, pipeline)
            .ifPresent(stop ->
                log.atInfo()
                    .setMessage("stop voided by read")
                    .addKeyValue("task", taskId)
                    .addKeyValue("trigger", stop.trigger())
                    .addKeyValue("pipeline", pipeline)
                    .log());
      }
      case RoundReading.Refused refused ->
          endings
              .endOnRefusal(taskId, refused.result().kind(), refused.request())
              .ifPresent(stop ->
                  log.atInfo()
                      .setMessage("stop voided by read")
                      .addKeyValue("task", taskId)
                      .addKeyValue("trigger", stop.trigger())
                      .addKeyValue("request", "gone")
                      .log());
    }
  }
}
