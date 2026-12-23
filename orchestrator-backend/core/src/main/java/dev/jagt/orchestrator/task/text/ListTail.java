package dev.jagt.orchestrator.task.text;

import java.util.List;

/** The last entries of a list, all of it when it is shorter. */
public final class ListTail {

  private ListTail() {}

  public static <T> List<T> last(List<T> list, int count) {
    return list.subList(Math.max(0, list.size() - count), list.size());
  }
}
