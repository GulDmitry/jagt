package dev.jagt.orchestrator.port.terminal;

import dev.jagt.orchestrator.task.observe.Reading;

/**
 * A live view of one window of a session host: what it prints as it prints it, and a way to type
 * into it. Not a {@link TerminalDriver}, which shows a session on this machine's screen.
 *
 * <p>Each view is its own; any number may watch one window and every one may type. The window has
 * the size of the views while they last and its own again once the last is closed.
 */
@FunctionalInterface
public interface WindowStream {

  /**
   * The view of the named window sized {@code columns} by {@code rows}: {@code Gone} when no window
   * holds the name, {@code Unreadable} when the window is there and cannot be opened.
   */
  Reading<WindowView> open(String session, String window, int columns, int rows, OutputSink sink);

  /** Where a view's output arrives. Called from the stream's own thread, never concurrently. */
  interface OutputSink {

    /** The screen as it is when the view opens, then each piece of output in order. */
    void output(byte[] bytes);

    /** The view can no longer follow the window: it was closed, or the host ended it. */
    void ended(String cause);
  }

  /** One open view; closing it more than once is harmless. */
  interface WindowView extends AutoCloseable {

    /** Types {@code text} as a human would. */
    void type(String text);

    /** Gives the window the size of this view's screen. */
    void resize(int columns, int rows);

    @Override
    void close();
  }
}
