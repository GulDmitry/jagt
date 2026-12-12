package dev.jagt.orchestrator;

import dev.jagt.orchestrator.port.StateEvents.StateWritten;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.context.event.SimpleApplicationEventMulticaster;

/** A listener failing on a written state neither fails the write nor stops the next listener. */
@Slf4j
public class StateWrittenIsolation extends SimpleApplicationEventMulticaster {

  private final Isolated isolated = new Isolated();

  @Override
  protected void invokeListener(ApplicationListener<?> listener, ApplicationEvent event) {
    if (event instanceof PayloadApplicationEvent<?> payload
        && payload.getPayload() instanceof StateWritten) {
      isolated.invoke(listener, event);
    } else {
      super.invokeListener(listener, event);
    }
  }

  private static final class Isolated extends SimpleApplicationEventMulticaster {

    Isolated() {
      super();
      setErrorHandler(failure ->
          log.atWarn()
              .setMessage("state listener failed")
              .addKeyValue("cause", failure.toString())
              .addKeyValue("effect", "write completed")
              .setCause(failure)
              .log());
    }

    void invoke(ApplicationListener<?> listener, ApplicationEvent event) {
      invokeListener(listener, event);
    }
  }
}
