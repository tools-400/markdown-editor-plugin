/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.function.Supplier;

import org.junit.Before;
import org.junit.Test;

import de.tools400.markdowneditor.preview.IeHangDetector;

/**
 * Tests the decision, when the pending paint of the hidden window of the
 * Internet Explorer is discarded.
 */
public class IeHangDetectorTest {

    private static final long HIDDEN_WINDOW = 0x20C82;
    private static final long STALE = IeHangDetector.STALE_HEARTBEAT_MILLIS;

    private static final StackTraceElement[] HANGING = new StackTraceElement[] {
        new StackTraceElement("org.eclipse.swt.internal.win32.OS", "DispatchMessageW", null, -2), //$NON-NLS-1$ //$NON-NLS-2$
        new StackTraceElement("org.eclipse.swt.internal.win32.OS", "DispatchMessage", "OS.java", 2552), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        new StackTraceElement("org.eclipse.swt.widgets.Display", "readAndDispatch", "Display.java", 3822) }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

    /** SWT of RDi 9.8 and 9.9 has no <i>DispatchMessageW</i>. */
    private static final StackTraceElement[] HANGING_SWT_3_119 = new StackTraceElement[] {
        new StackTraceElement("org.eclipse.swt.internal.win32.OS", "DispatchMessage", null, -2), //$NON-NLS-1$ //$NON-NLS-2$
        new StackTraceElement("org.eclipse.swt.widgets.Display", "readAndDispatch", "Display.java", 3700) }; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

    private static final StackTraceElement[] CALLBACK = new StackTraceElement[] {
        new StackTraceElement("org.eclipse.swt.widgets.Display", "windowProc", "Display.java", 5000), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        HANGING[0], HANGING[1], HANGING[2] };

    private FakeWindows windows;
    private IeHangDetector detector;
    private int stackCalls;

    @Before
    public void setUp() {
        windows = new FakeWindows();
        detector = new IeHangDetector(windows);
        stackCalls = 0;
    }

    @Test
    public void testHangIsRepaired() {
        for (int i = 1; i < IeHangDetector.HITS; i++) {
            assertEquals("Check " + i, 0, check(STALE, HANGING)); //$NON-NLS-1$
        }
        assertEquals(HIDDEN_WINDOW, check(STALE, HANGING));
        assertEquals(1, windows.discards);
    }

    @Test
    public void testNothingIsReadWhileTheUserInterfaceAnswers() {
        for (int i = 0; i < 20; i++) {
            assertEquals(0, check(STALE - 1, HANGING));
        }
        assertEquals("Windows searched", 0, windows.searches); //$NON-NLS-1$
        assertEquals("Stacks read", 0, stackCalls); //$NON-NLS-1$
        assertEquals(0, windows.discards);
    }

    @Test
    public void testOneMissIsTolerated() {
        check(STALE, HANGING);
        check(STALE, HANGING);
        check(STALE, CALLBACK);
        check(STALE, HANGING);
        assertEquals(0, check(STALE, HANGING));
        assertEquals(HIDDEN_WINDOW, check(STALE, HANGING));
    }

    @Test
    public void testAnsweringUserInterfaceStartsAnew() {
        checkHanging(IeHangDetector.HITS - 1);
        assertEquals(0, check(0, HANGING));
        checkHanging(IeHangDetector.HITS - 1);
        assertEquals(0, windows.discards);
        assertEquals(HIDDEN_WINDOW, check(STALE, HANGING));
    }

    @Test
    public void testRepairStartsAnew() {
        checkHanging(IeHangDetector.HITS);
        assertEquals(1, windows.discards);
        checkHanging(IeHangDetector.HITS - 1);
        assertEquals(1, windows.discards);
        assertEquals(HIDDEN_WINDOW, check(STALE, HANGING));
        assertEquals(2, windows.discards);
    }

    @Test
    public void testNoRepairWithoutPendingPaint() {
        windows.isPending = false;
        checkHanging(IeHangDetector.CHECKS * 2);
        assertEquals(0, windows.discards);
    }

    @Test
    public void testNoRepairInCallbackOfSwt() {
        for (int i = 0; i < IeHangDetector.CHECKS * 2; i++) {
            assertEquals(0, check(STALE, CALLBACK));
        }
        assertEquals(0, windows.discards);
    }

    @Test
    public void testNoRepairWithoutHiddenWindow() {
        windows.hiddenWindow = 0;
        checkHanging(IeHangDetector.CHECKS * 2);
        assertEquals(0, windows.discards);
    }

    @Test
    public void testNoRepairOfWindowOfOtherProgram() {
        // The window was destroyed, and its number belongs to another program
        // now
        checkHanging(IeHangDetector.HITS - 1);
        windows.isOwn = false;
        assertEquals(0, check(STALE, HANGING));
        assertEquals(0, windows.discards);
    }

    @Test
    public void testNoRepairIfPaintCameMeanwhile() {
        checkHanging(IeHangDetector.HITS - 1);
        windows.pendingChecksLeft = 1;
        assertEquals(0, check(STALE, HANGING));
        assertEquals(0, windows.discards);
    }

    @Test
    public void testHangIsRepairedWithSwtOfRdi98() {
        for (int i = 1; i < IeHangDetector.HITS; i++) {
            assertEquals("Check " + i, 0, check(STALE, HANGING_SWT_3_119)); //$NON-NLS-1$
        }
        assertEquals(HIDDEN_WINDOW, check(STALE, HANGING_SWT_3_119));
    }

    @Test
    public void testIsInDispatchMessage() {
        assertTrue(IeHangDetector.isInDispatchMessage(HANGING));
        assertTrue("SWT of RDi 9.8 and 9.9", IeHangDetector.isInDispatchMessage(HANGING_SWT_3_119)); //$NON-NLS-1$
        // The wrapper of SWT of RDi 9.6 in Java: no native call
        assertFalse(IeHangDetector.isInDispatchMessage(new StackTraceElement[] { HANGING[1], HANGING[2] }));
        assertFalse(IeHangDetector.isInDispatchMessage(CALLBACK));
        assertFalse(IeHangDetector.isInDispatchMessage(new StackTraceElement[0]));
        assertFalse(IeHangDetector.isInDispatchMessage(null));
    }

    private void checkHanging(int aCount) {
        for (int i = 0; i < aCount; i++) {
            check(STALE, HANGING);
        }
    }

    private long check(long aHeartbeatAge, StackTraceElement[] aStack) {
        Supplier<StackTraceElement[]> stack = () -> {
            stackCalls++;
            return aStack;
        };
        return detector.check(aHeartbeatAge, stack);
    }

    /** Windows with one hidden window, whose state the test sets. */
    private static class FakeWindows implements IeHangDetector.Windows {

        long hiddenWindow = HIDDEN_WINDOW;
        boolean isOwn = true;
        boolean isPending = true;
        /**
         * Number of calls of <i>hasPendingPaint()</i>, after which the paint
         * came, or -1.
         */
        int pendingChecksLeft = -1;
        int searches;
        int discards;

        @Override
        public long findHiddenWindow() {
            searches++;
            return hiddenWindow;
        }

        @Override
        public boolean isHiddenWindow(long aWindow) {
            return isOwn && aWindow == hiddenWindow && aWindow != 0;
        }

        @Override
        public boolean hasPendingPaint(long aWindow) {
            if (pendingChecksLeft == 0) {
                return false;
            }
            if (pendingChecksLeft > 0) {
                pendingChecksLeft--;
            }
            return isPending;
        }

        @Override
        public boolean discardPendingPaint(long aWindow) {
            discards++;
            return true;
        }
    }
}
