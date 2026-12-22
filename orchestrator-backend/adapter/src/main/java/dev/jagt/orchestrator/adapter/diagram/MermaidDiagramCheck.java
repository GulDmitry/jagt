package dev.jagt.orchestrator.adapter.diagram;

import dev.jagt.orchestrator.port.DiagramCheck;
import dev.jagt.orchestrator.port.PortFailure;
import java.util.Optional;
import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Engine;
import org.graalvm.polyglot.PolyglotException;
import org.graalvm.polyglot.Value;
import org.springframework.stereotype.Component;

/** Mermaid's own parser, run by GraalJS in the JVM on the bundle the board serves. */
@Component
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
  public Optional<String> firstError(String fence) {
    try (Context context = Context.newBuilder("js").engine(engine).build()) {
      context.eval("js", GLOBALS);
      context.eval(bundle.source());
      Value global = context.getBindings("js");
      global.putMember("__fence", fence);
      context.eval("js", PARSE);
      Value verdict = global.getMember("__verdict");
      if (verdict == null || verdict.isNull()) {
        throw new PortFailure("the Mermaid parser gave no verdict on: " + fence);
      }
      String error = verdict.asString();
      return error.isEmpty() ? Optional.empty() : Optional.of(error);
    } catch (PolyglotException e) {
      throw new PortFailure("the Mermaid parser failed to run on: " + fence + ": " + e, e);
    }
  }
}
