/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.preview;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * Decides, whether the Internet Explorer hangs in its hidden window, and frees
 * it. The Internet Explorer 11 runs the work, that waits for the next paint, in
 * the paint of its hidden window. Sometimes it waits there for another paint of
 * this window, which never comes: it loops forever, and the user interface of
 * RDi no longer answers. Discarding the pending paint of the hidden window ends
 * the loop.
 * <p>
 * The decision does not call Windows itself, so that it can be tested.
 */
public class IeHangDetector {

    /** The user interface did not run a task for this time. */
    public static final long STALE_HEARTBEAT_MILLIS = 3000;

    /** Number of the last checks, that count. */
    public static final int CHECKS = 6;

    /**
     * Number of hits among the last checks, after which the paint is discarded.
     */
    public static final int HITS = 5;

    private static final String DISPATCH_CLASS = "org.eclipse.swt.internal.win32.OS"; //$NON-NLS-1$

    /** The native method of SWT of RDi 9.6, and of RDi 9.8 and 9.9. */
    private static final List<String> DISPATCH_METHODS = Arrays.asList("DispatchMessageW", "DispatchMessage"); //$NON-NLS-1$ //$NON-NLS-2$

    /**
     * Access to the hidden window of the Internet Explorer of the thread of the
     * user interface of this process.
     */
    public interface Windows {

        /**
         * @return the hidden window, or 0, if there is none
         */
        long findHiddenWindow();

        /**
         * @param aWindow - a window
         * @return <code>true</code>, if the window is the hidden window
         */
        boolean isHiddenWindow(long aWindow);

        /**
         * @param aWindow - the hidden window
         * @return <code>true</code>, if the window waits for a paint
         */
        boolean hasPendingPaint(long aWindow);

        /**
         * @param aWindow - the hidden window
         * @return <code>true</code>, if the pending paint was discarded
         */
        boolean discardPendingPaint(long aWindow);
    }

    private final Windows windows;
    private final boolean[] hits = new boolean[CHECKS];
    private int next;

    /**
     * @param someWindows - access to the hidden window
     */
    public IeHangDetector(Windows someWindows) {
        windows = someWindows;
    }

    /**
     * Checks once, whether the Internet Explorer hangs, and discards the
     * pending paint of its hidden window, if it hung for <i>HITS</i> of the
     * last <i>CHECKS</i> checks.
     *
     * @param aHeartbeatAge - milliseconds since the thread of the user
     *        interface ran a task
     * @param aStack - gets the stack of the thread of the user interface, only
     *        if it did not run a task for <i>STALE_HEARTBEAT_MILLIS</i>
     * @return the window, whose pending paint was discarded, or 0
     */
    public long check(long aHeartbeatAge, Supplier<StackTraceElement[]> aStack) {

        if (aHeartbeatAge < STALE_HEARTBEAT_MILLIS) {
            reset();
            return 0;
        }

        long window = windows.findHiddenWindow();
        boolean isHit = window != 0 && isInDispatchMessage(aStack.get()) && windows.hasPendingPaint(window);
        hits[next] = isHit;
        next = (next + 1) % CHECKS;
        if (!isHit || countHits() < HITS) {
            return 0;
        }

        reset();
        // The window can have been destroyed in the meantime, and its number
        // can belong to a window of another program now
        if (windows.isHiddenWindow(window) && windows.hasPendingPaint(window) && windows.discardPendingPaint(window)) {
            return window;
        }

        return 0;
    }

    /**
     * Returns, whether a thread of the user interface is in the native call,
     * that dispatches a message, and not in a callback of SWT. The hanging
     * Internet Explorer never returns from this call. It is
     * <i>OS.DispatchMessageW</i> in SWT of RDi 9.6 and
     * <i>OS.DispatchMessage</i> in SWT of RDi 9.8 and 9.9. In SWT of RDi 9.6,
     * <i>OS.DispatchMessage</i> is the method in Java, that calls the native
     * one.
     *
     * @param aStack - stack of the thread of the user interface
     * @return <code>true</code>, if the thread is in the native call
     */
    public static boolean isInDispatchMessage(StackTraceElement[] aStack) {
        return aStack != null && aStack.length > 0 && aStack[0].isNativeMethod() && DISPATCH_CLASS.equals(aStack[0].getClassName())
            && DISPATCH_METHODS.contains(aStack[0].getMethodName());
    }

    private int countHits() {
        int count = 0;
        for (boolean isHit : hits) {
            if (isHit) {
                count++;
            }
        }
        return count;
    }

    private void reset() {
        for (int i = 0; i < CHECKS; i++) {
            hits[i] = false;
        }
    }
}
