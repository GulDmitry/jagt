package dev.jagt.orchestrator.stand;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.DynamicTestInvocationContext;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.opentest4j.TestAbortedException;

/** Notes whether a dynamic test failed, a skipped one not; a TestWatcher is never told of those. */
public final class DynamicFailureWatch implements InvocationInterceptor, ParameterResolver {

  private boolean failed;

  public boolean failed() {
    return failed;
  }

  @Override
  public boolean supportsParameter(ParameterContext parameter, ExtensionContext extension) {
    return parameter.getParameter().getType() == DynamicFailureWatch.class;
  }

  @Override
  public Object resolveParameter(ParameterContext parameter, ExtensionContext extension) {
    return this;
  }

  @Override
  public void interceptDynamicTest(
      Invocation<@Nullable Void> invocation,
      DynamicTestInvocationContext invocationContext,
      ExtensionContext extensionContext)
      throws Throwable {
    boolean passed = false;
    try {
      invocation.proceed();
      passed = true;
    } catch (TestAbortedException skipped) {
      passed = true;
      throw skipped;
    } finally {
      failed |= !passed;
    }
  }
}
