/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.preview;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import org.eclipse.swt.browser.Browser;
import org.eclipse.swt.widgets.Display;

import de.tools400.markdowneditor.MarkdownEditorPlugin;

/**
 * Frees the user interface, when the Internet Explorer hangs in its hidden
 * window, see {@link IeHangDetector}. It watches the thread of the user
 * interface, as long as a preview shows the Internet Explorer. All browsers of
 * the Internet Explorer in this thread share the hidden window, so it frees
 * them all.
 * <p>
 * The thread of the user interface sets a time twice a second. Only if it did
 * not for some seconds, a thread of the watchdog looks at its stack and at the
 * hidden window.
 */
public final class IeHangWatchdog {

    private static final String BROWSER_TYPE_IE = "ie"; //$NON-NLS-1$
    private static final String THREAD_NAME = "Markdown Editor: watchdog of the Internet Explorer"; //$NON-NLS-1$

    private static final int HEARTBEAT_MILLIS = 500;
    private static final long CHECK_MILLIS = 1000;

    private static IeHangWatchdog instance;
    private static int browserCount;
    private static boolean isFailureLogged;

    private final Display display;
    private final Thread uiThread;
    private final IeHangDetector detector;
    private final ScheduledExecutorService executor;
    private final Runnable heartbeat = this::beat;

    /** Time of the last heartbeat, of <i>System.nanoTime()</i>. */
    private volatile long lastBeat;
    private volatile boolean isStopped;

    private IeHangWatchdog(Display aDisplay, IeHangDetector.Windows someWindows) {

        display = aDisplay;
        uiThread = aDisplay.getThread();
        detector = new IeHangDetector(someWindows);
        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, THREAD_NAME);
            thread.setDaemon(true);
            return thread;
        });

        beat();
        executor.scheduleWithFixedDelay(this::check, CHECK_MILLIS, CHECK_MILLIS, TimeUnit.MILLISECONDS);
    }

    /**
     * Watches the thread of the user interface, until the browser is disposed,
     * if the browser is the Internet Explorer. Must be called in the thread of
     * the user interface.
     *
     * @param aBrowser - browser of a preview
     */
    public static synchronized void watch(Browser aBrowser) {

        if (!BROWSER_TYPE_IE.equals(aBrowser.getBrowserType())) {
            return;
        }

        if (instance == null) {
            Win32Windows windows;
            try {
                windows = Win32Windows.create();
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                // Once, so that a hang can be explained later
                if (!isFailureLogged) {
                    isFailureLogged = true;
                    logWarning("The watchdog of the Internet Explorer cannot run with this version of SWT.", e); //$NON-NLS-1$
                }
                return;
            }
            instance = new IeHangWatchdog(aBrowser.getDisplay(), windows);
        }

        browserCount++;
        aBrowser.addDisposeListener(event -> unwatch());
    }

    private static synchronized void unwatch() {
        browserCount--;
        if (browserCount == 0 && instance != null) {
            instance.stop();
            instance = null;
        }
    }

    private void beat() {
        if (!isStopped && !display.isDisposed()) {
            lastBeat = System.nanoTime();
            display.timerExec(HEARTBEAT_MILLIS, heartbeat);
        }
    }

    private void check() {
        try {
            long heartbeatAge = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - lastBeat);
            if (detector.check(heartbeatAge, uiThread::getStackTrace) != 0) {
                logWarning("The Internet Explorer hung in its hidden window. Its pending paint was discarded.", null); //$NON-NLS-1$
            }
        } catch (RuntimeException e) {
            isStopped = true;
            executor.shutdown();
            MarkdownEditorPlugin plugin = MarkdownEditorPlugin.getDefault();
            if (plugin != null) {
                plugin.logError("The watchdog of the Internet Explorer stopped.", e); //$NON-NLS-1$
            }
        }
    }

    /** Must be called in the thread of the user interface. */
    private void stop() {
        isStopped = true;
        executor.shutdownNow();
        if (!display.isDisposed()) {
            display.timerExec(-1, heartbeat);
        }
    }

    private static void logWarning(String aMessage, Throwable anException) {
        MarkdownEditorPlugin plugin = MarkdownEditorPlugin.getDefault();
        if (plugin != null) {
            plugin.logWarning(aMessage, anException);
        }
    }
}
