package dev.jagt.orchestrator.adapter.diagram;

import dev.jagt.orchestrator.port.DiagramCheck;
import dev.jagt.orchestrator.service.Causes;
import dev.jagt.orchestrator.task.observe.Observation;
import dev.jagt.orchestrator.task.observe.Reading;
import lombok.extern.slf4j.Slf4j;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Engine;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Value;
import org.springframework.stereotype.Component;

/** Mermaid's own parser, run by GraalJS in the JVM on the bundle the board serves. */
@Component
@Slf4j
class MermaidDiagramCheck implements DiagramCheck {

  private static final String GLOBALS = "var window = globalThis; var self = globalThis;";
  private static final String PARSE =
      """
      globalThis.__verdict = undefined;
      mermaid.parse(globalThis.__fence).then(
        () => { globalThis.__verdict = ''; },
        (e) => { globalThis.__verdict = String((e && e.message) || e).split('\\n')[0]; });
      """;

  private final Engine engine =
      Engine.newBuilder().option("engine.WarnInterpreterOnly", "false").build();
  private final MermaidBundle bundle;

  MermaidDiagramCheck(MermaidBundle bundle) {
    this.bundle = bundle;
  }

  @Override
  public Reading<String> firstError(String fence) {
    try (Context context = Context.newBuilder("js").engine(engine).build()) {
      context.eval("js", GLOBALS);
      context.eval(bundle.source());
      Value global = context.getBindings("js");
      global.putMember("__fence", fence);
      context.eval("js", PARSE);
      Value verdict = global.getMember("__verdict");
      if (verdict == null || verdict.isNull()) {
        log.atWarn()
            .setMessage("mermaid parse failed")
            .addKeyValue("cause", "the parser gave no verdict")
            .addKeyValue("effect", "the diagram goes unchecked")
            .log();
        return new Reading.Unreadable<>(Observation.Cause.FAILED);
      }
      String error = verdict.asString();
      return error.isEmpty() ? new Reading.Gone<>() : new Reading.Read<>(error);
    } catch (PolyglotException e) {
      log.atWarn()
          .setMessage("mermaid parse failed")
          .addKeyValue("cause", Causes.of(e))
          .addKeyValue("effect", "the diagram goes unchecked")
          .setCause(e)
          .log();
      return new Reading.Unreadable<>(Observation.Cause.FAILED);
    }
  }
}
