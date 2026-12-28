package dev.jagt.orchestrator.notify.template;

import dev.jagt.orchestrator.notify.template.sphere.Declarations;
import dev.jagt.orchestrator.notify.template.sphere.PointSubject;
import dev.jagt.orchestrator.notify.template.sphere.Spheres;
import dev.jagt.orchestrator.notify.template.sphere.Values;
import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Every placeholder a route's text, a route's {@code when:} and a model channel's input accept,
 * each declared once with its sphere and its read by the sphere's own class.
 */
@Component
public class Placeholders {

  private final Declarations declarations;

  public Placeholders(BoardUrl board, NextMove next, ConfigService config, CodeHost codeHost) {
    declarations = Spheres.declared(board, next, config, codeHost);
  }

  public List<String> names() {
    return declarations.names();
  }

  /** The names that read a task: all but those standing for any point. */
  public List<String> taskNames() {
    return declarations.taskNames();
  }

  public Values of(PointSubject subject) {
    return declarations.of(subject);
  }
}
