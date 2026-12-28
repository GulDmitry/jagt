package dev.jagt.orchestrator.board;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.assertions.PlaywrightAssertions;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;

final class BoardBrowser implements ParameterResolver, AfterEachCallback {

  private static final ExtensionContext.Namespace BROWSERS =
      ExtensionContext.Namespace.create(BoardBrowser.class);

  private static final Duration ASSERTION_TIMEOUT = Duration.ofSeconds(15);

  @Override
  public void afterEach(ExtensionContext context) {
    Optional.ofNullable(
            context.getStore(BROWSERS).remove(CoveredPagesModel.class, CoveredPagesModel.class))
        .ifPresent(CoveredPagesModel::close);
  }

  @Override
  public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
    Class<?> type = parameter.getParameter().getType();
    return type == Browser.class
        || type == BrowserContext.class
        || type == Page.class
        || type == CoveredPagesModel.class;
  }

  @Override
  public Object resolveParameter(ParameterContext parameter, ExtensionContext context) {
    Browser browser =
        context
            .getRoot()
            .getStore(BROWSERS)
            .computeIfAbsent(Launched.class, _ -> new Launched(), Launched.class)
            .browser;
    if (parameter.getParameter().getType() == Browser.class) {
      return browser;
    }
    CoveredPagesModel covered =
        context
            .getStore(BROWSERS)
            .computeIfAbsent(
                CoveredPagesModel.class,
                _ -> new CoveredPagesModel(browser),
                CoveredPagesModel.class);
    if (parameter.getParameter().getType() == CoveredPagesModel.class) {
      return covered;
    }
    if (parameter.getParameter().getType() == Page.class) {
      return covered.newPage();
    }
    return covered.context();
  }

  private static final class Launched implements AutoCloseable {

    private final Playwright playwright = Playwright.create();
    private final Browser browser = playwright.chromium().launch();

    Launched() {
      PlaywrightAssertions.setDefaultAssertionTimeout((double) ASSERTION_TIMEOUT.toMillis());
    }

    @Override
    public void close() {
      browser.close();
      playwright.close();
    }
  }
}
