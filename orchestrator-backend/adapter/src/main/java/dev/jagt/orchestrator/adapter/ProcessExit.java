package dev.jagt.orchestrator.adapter;

import dev.jagt.orchestrator.port.host.ExitAfterAnswer;
import java.time.Duration;
import java.util.function.IntConsumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class ProcessExit implements ExitAfterAnswer {

  private static final Duration GRACE = Duration.ofSeconds(2);

  private final ConfigurableApplicationContext context;
  private final IntConsumer terminate;

  public ProcessExit(
      ConfigurableApplicationContext context, @Qualifier("jvmTermination") IntConsumer terminate) {
    this.context = context;
    this.terminate = terminate;
  }

  @Override
  public void afterAnswer(int code) {
    log.atInfo()
        .setMessage("jagt exits")
        .addKeyValue("code", code)
        .addKeyValue("graceMs", GRACE.toMillis())
        .log();
    Thread.ofPlatform()
        .name("jagt-exit")
        .start(() -> {
          try {
            Thread.sleep(GRACE);
          } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return;
          }
          terminate.accept(SpringApplication.exit(context, () -> code));
        });
  }
}
