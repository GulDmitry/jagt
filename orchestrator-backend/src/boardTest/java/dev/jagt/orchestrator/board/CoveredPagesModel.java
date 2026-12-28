package dev.jagt.orchestrator.board;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import java.util.Objects;

final class CoveredPagesModel implements AutoCloseable {

  private static final long ONE_MINUTE = 60_000L;

  private final PageCoverageModel coverage;
  private final BrowserContext context;

  CoveredPagesModel(Browser browser) {
    context = browser.newContext();
    context.clock().install();
    coverage = new PageCoverageModel(context);
  }

  BrowserContext context() {
    return context;
  }

  Page newPage() {
    return context.newPage();
  }

  String urlOpenedBy(Runnable action) {
    return context.waitForPage(action).url();
  }

  void runClockFor(long millis) {
    context.clock().runFor(millis);
  }

  void setClockTime(long epochMillis) {
    context.clock().setFixedTime(epochMillis);
  }

  void pauseClockOneMinuteAhead(Page paused) {
    long pageNow = ((Number) Objects.requireNonNull(paused.evaluate("Date.now()"))).longValue();
    context.clock().pauseAt(pageNow + ONE_MINUTE);
  }

  void retire(Page page) {
    coverage.take(page);
    page.close();
  }

  @Override
  public void close() {
    coverage.writeWhereAsked();
    context.pages().forEach(Page::unrouteAll);
    context.unrouteAll();
    context.close();
  }
}
