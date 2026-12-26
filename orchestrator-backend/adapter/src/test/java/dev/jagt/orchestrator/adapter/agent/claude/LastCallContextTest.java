package dev.jagt.orchestrator.adapter.agent.claude;

import static org.assertj.core.api.Assertions.assertThat;

import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LastCallContextTest {

  @Test
  void sumsInputCacheWriteAndCacheReadOfTheNewestCall(@TempDir Path root) throws Exception {
    Path log =
        Files.writeString(
            root.resolve("session.jsonl"),
            """
            {"type":"assistant","message":{"id":"m1","usage":{"input_tokens":5,"cache_creation_input_tokens":10,"cache_read_input_tokens":1000,"output_tokens":9}}}
            {"type":"user","message":{"content":"go on"}}
            {"type":"assistant","message":{"id":"m2","usage":{"input_tokens":3,"cache_creation_input_tokens":200,"cache_read_input_tokens":150000,"output_tokens":7}}}
            {"type":"user","message":{"content":"thanks"}}
            """);

    Reading<Long> context = LastCallContext.of(log);

    assertThat(context).isEqualTo(new Reading.Read<>(150_203L));
  }

  @Test
  void ignoresTheCallOfSubagents(@TempDir Path root) throws Exception {
    Path log =
        Files.writeString(
            root.resolve("session.jsonl"),
            """
            {"type":"assistant","message":{"id":"m1","usage":{"input_tokens":1,"cache_read_input_tokens":4000}}}
            {"type":"assistant","isSidechain":true,"message":{"id":"m2","usage":{"input_tokens":1,"cache_read_input_tokens":90000}}}
            """);

    Reading<Long> context = LastCallContext.of(log);

    assertThat(context).isEqualTo(new Reading.Read<>(4_001L));
  }

  @Test
  void readsNothingBeforeTheTailWindowOfLargeLog(@TempDir Path root) throws Exception {
    String call =
        "{\"type\":\"assistant\",\"message\":{\"id\":\"m1\",\"usage\":"
            + "{\"input_tokens\":1,\"cache_read_input_tokens\":7}}}\n";
    String filler =
        "{\"type\":\"user\",\"message\":{\"content\":\"" + "x".repeat(2_000_000) + "\"}}\n";
    Path log = Files.writeString(root.resolve("session.jsonl"), call + filler);

    Reading<Long> context = LastCallContext.of(log);

    assertThat(context).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void answersGoneWhereTheLogHoldsNoCall(@TempDir Path root) throws Exception {
    Path log = Files.writeString(root.resolve("session.jsonl"), "{\"type\":\"user\"}\n");

    Reading<Long> context = LastCallContext.of(log);

    assertThat(context).isEqualTo(new Reading.Gone<>());
  }

  @Test
  void answersUnreadableWhereTheLogFailedToRead(@TempDir Path root) {
    Reading<Long> context = LastCallContext.of(root.resolve("gone.jsonl"));

    assertThat(context).isEqualTo(new Reading.Unreadable<>(Observation.Cause.FAILED));
  }
}
