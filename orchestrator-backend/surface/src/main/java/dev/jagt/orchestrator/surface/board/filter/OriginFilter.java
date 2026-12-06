package dev.jagt.orchestrator.surface.board.filter;

import dev.jagt.orchestrator.service.OriginContext;
import dev.jagt.orchestrator.task.turn.ActionOrigin;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class OriginFilter extends OncePerRequestFilter {

  private static final String MCP_PATH = "/mcp";

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    ActionOrigin origin = originOf(request);
    if (origin == null) {
      chain.doFilter(request, response);
      return;
    }
    try (var _ = OriginContext.open(origin)) {
      chain.doFilter(request, response);
    }
  }

  private static @Nullable ActionOrigin originOf(HttpServletRequest request) {
    String path = request.getServletPath();
    if (MCP_PATH.equals(path)) {
      return ActionOrigin.MCP;
    }
    return path.startsWith("/api/") ? ActionOrigin.BOARD : null;
  }
}
