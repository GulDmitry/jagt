package dev.jagt.orchestrator.notify.template.sphere;

import dev.jagt.orchestrator.port.codehost.CodeHost;
import dev.jagt.orchestrator.service.ConfigService;
import dev.jagt.orchestrator.service.NextMove;
import dev.jagt.orchestrator.service.log.BoardUrl;

/** Every sphere's placeholders, declared once into the catalogue a template reads. */
public final class Spheres {

  private Spheres() {}

  public static Declarations declared(
      BoardUrl board, NextMove next, ConfigService config, CodeHost codeHost) {
    var declarations = new Declarations();
    RequestSphere.declare(declarations, codeHost);
    TaskSphere.declare(declarations, next, config);
    DeploySphere.declare(declarations);
    BoardSphere.declare(declarations, board);
    return declarations;
  }
}
