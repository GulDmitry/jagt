package dev.jagt.orchestrator;

import dev.jagt.orchestrator.port.StateEvents;
import dev.jagt.orchestrator.protocol.read.RetryPolicy;
import java.time.Clock;
import java.util.function.IntConsumer;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * What a bean needs from the runtime and cannot make itself: a clock, an exit, an event hook, a
 * policy.
 */
@Configuration
public class RuntimeWiring {

  public static Clock utcClock() {
    return Clock.systemUTC();
  }

  @Bean
  public Clock clock() {
    return utcClock();
  }

  @Bean
  public IntConsumer jvmTermination() {
    return System::exit;
  }

  @Bean
  public StateWrittenIsolation applicationEventMulticaster() {
    return new StateWrittenIsolation();
  }

  @Bean
  public StateEvents stateEvents(ApplicationEventPublisher publisher) {
    return publisher::publishEvent;
  }

  @Bean
  public RetryPolicy paidRead() {
    return RetryPolicy.PAID_READ;
  }
}
