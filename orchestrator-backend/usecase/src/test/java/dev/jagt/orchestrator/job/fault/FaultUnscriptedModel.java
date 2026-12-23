package dev.jagt.orchestrator.job.fault;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

record FaultUnscriptedModel(String port) implements Answer<Object> {

  static <T> T port(Class<T> type, String name) {
    return mock(type, withSettings().stubOnly().defaultAnswer(new FaultUnscriptedModel(name)));
  }

  @Override
  public Object answer(InvocationOnMock call) throws Throwable {
    if (call.getMethod().getDeclaringClass() == Object.class) {
      return RETURNS_DEFAULTS.answer(call);
    }
    throw new UnscriptedCallModel(port, call.getMethod().getName());
  }
}
