package dev.jagt.orchestrator.adapter.diagram;

import dev.jagt.orchestrator.port.PortFailure;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.graalvm.polyglot.Source;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** The Mermaid bundle the board serves, read once from the classpath. */
@Component
class MermaidBundle {

  static final String RESOURCE = "/static/vendor/mermaid.min.js";

  private @Nullable Source source;

  synchronized Source source() {
    Source held = source;
    if (held == null) {
      held = read();
      source = held;
    }
    return held;
  }

  private static Source read() {
    try (InputStream in = MermaidBundle.class.getResourceAsStream(RESOURCE)) {
      if (in == null) {
        throw new PortFailure("the Mermaid bundle " + RESOURCE + " is not on the classpath");
      }
      return Source.newBuilder(
              "js", new String(in.readAllBytes(), StandardCharsets.UTF_8), "mermaid.min.js")
          .buildLiteral();
    } catch (IOException e) {
      throw new PortFailure("the Mermaid bundle " + RESOURCE + " could not be read: " + e, e);
    }
  }
}
