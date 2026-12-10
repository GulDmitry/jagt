package dev.jagt.orchestrator.port.terminal;

/**
 * Where an agent's session LIVES: something keeping a process running after whoever started it
 * walks away, and letting a human attach later. Not a {@link TerminalDriver}, which only shows a
 * session to a human; the two are swapped independently.
 *
 * <p>The model is two levels: one SESSION holds WINDOWS, usually one per task. A host without that
 * shape maps a window onto whatever it has, as long as the window can be found again by its name.
 *
 * <p>Every failure of a host is an {@link IllegalStateException}, so a caller names that type.
 */
public interface SessionHost extends TaskWindows, CommandWindows, WindowScreen, WindowInput {}
