/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.workbenchtest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.util.function.BooleanSupplier;

import org.eclipse.swt.SWT;
import org.eclipse.swt.browser.Browser;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import de.tools400.markdowneditor.preview.IeHangWatchdog;
import de.tools400.markdowneditor.preview.Win32Windows;

/**
 * Tests the access to the hidden window of the Internet Explorer with the SWT
 * of the running RDi, and the start and end of the watchdog. The hang itself
 * cannot be caused on purpose.
 */
public class IeHangWatchdogTest {

    private static final int TIMEOUT = 15000;
    private static final String WATCHDOG_THREAD = "Markdown Editor: watchdog of the Internet Explorer"; //$NON-NLS-1$

    private Shell shell;
    private Browser browser;

    @Before
    public void setUp() throws Exception {
        // The shell is not opened: it takes neither the focus nor the screen
        shell = new Shell(Display.getCurrent());
        browser = new Browser(shell, SWT.NONE);
        assumeTrue("The browser is not the Internet Explorer", "ie".equals(browser.getBrowserType())); //$NON-NLS-1$ //$NON-NLS-2$
        browser.setText("<!DOCTYPE html><html><body>x</body></html>"); //$NON-NLS-1$
        waitFor("Page loaded", () -> { //$NON-NLS-1$
            try {
                return Boolean.TRUE.equals(browser.evaluate("return document.readyState == 'complete';")); //$NON-NLS-1$
            } catch (Exception e) {
                return false;
            }
        });
    }

    @After
    public void tearDown() {
        shell.dispose();
    }

    @Test
    public void testHiddenWindow() throws Exception {

        Win32Windows windows = Win32Windows.create();

        long hidden = windows.findHiddenWindow();
        assertTrue("Hidden window not found", hidden != 0); //$NON-NLS-1$
        assertTrue(windows.isHiddenWindow(hidden));
        assertFalse("The shell is no hidden window", windows.isHiddenWindow(shell.handle)); //$NON-NLS-1$

        // The watchdog calls from a thread of its own
        long[] found = new long[1];
        Thread thread = new Thread(() -> found[0] = windows.findHiddenWindow());
        thread.start();
        thread.join(TIMEOUT);
        assertEquals("Hidden window found by another thread", hidden, found[0]); //$NON-NLS-1$

        // Both work without a hang, too: the result depends on the moment
        windows.hasPendingPaint(hidden);
        assertTrue("Paint not discarded", windows.discardPendingPaint(hidden)); //$NON-NLS-1$
        assertFalse("Paint still pending", windows.hasPendingPaint(hidden)); //$NON-NLS-1$
        assertEquals("The browser does not work", "x", browser.evaluate("return document.body.innerText;")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testWatchdogEndsWithLastBrowser() throws Exception {

        Browser other = new Browser(shell, SWT.NONE);
        IeHangWatchdog.watch(browser);
        IeHangWatchdog.watch(other);
        waitFor("Watchdog started", this::isWatchdogRunning); //$NON-NLS-1$

        other.dispose();
        processEvents(2000);
        assertTrue("Watchdog ended with the first browser", isWatchdogRunning()); //$NON-NLS-1$

        browser.dispose();
        waitFor("Watchdog ended", () -> !isWatchdogRunning()); //$NON-NLS-1$
    }

    private boolean isWatchdogRunning() {
        return Thread.getAllStackTraces().keySet().stream().anyMatch(thread -> WATCHDOG_THREAD.equals(thread.getName()) && thread.isAlive());
    }

    private void processEvents(int aDuration) throws Exception {
        long end = System.currentTimeMillis() + aDuration;
        waitFor("", () -> System.currentTimeMillis() >= end); //$NON-NLS-1$
    }

    private void waitFor(String aDescription, BooleanSupplier aCondition) throws Exception {
        long end = System.currentTimeMillis() + TIMEOUT;
        while (!aCondition.getAsBoolean()) {
            assertTrue("Timeout: " + aDescription, System.currentTimeMillis() < end); //$NON-NLS-1$
            while (Display.getCurrent().readAndDispatch()) {
                // process all events
            }
            Thread.sleep(10);
        }
    }
}
