/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.preview;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.SWTError;
import org.eclipse.swt.SWTException;
import org.eclipse.swt.browser.Browser;
import org.eclipse.swt.browser.LocationAdapter;
import org.eclipse.swt.browser.LocationEvent;
import org.eclipse.swt.browser.ProgressAdapter;
import org.eclipse.swt.browser.ProgressEvent;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;

import de.tools400.markdowneditor.MarkdownEditorPlugin;
import de.tools400.markdowneditor.Messages;

/**
 * Displays the HTML of a document in the browser of SWT. The browser loads an
 * empty page once, afterwards only the body of the page is replaced, so that
 * the scroll position is kept. Links to other documents are not opened in this
 * browser, but passed on.
 */
public class MarkdownPreview {

    /** Line number of the end of the document. */
    public static final double END_OF_DOCUMENT = -1;

    private static final String BLANK_PAGE = "about:blank"; //$NON-NLS-1$
    private static final String STYLE_SHEET = "/css/preview.css"; //$NON-NLS-1$
    private static final String SCRIPT = "/js/preview.js"; //$NON-NLS-1$

    private final Consumer<String> linkHandler;

    private Browser browser;
    private boolean isLoaded;
    private String body = ""; //$NON-NLS-1$
    private int lineCount;
    private double pendingLine;

    /**
     * @param aLinkHandler - gets the URL of a link, that the user clicked
     */
    public MarkdownPreview(Consumer<String> aLinkHandler) {
        linkHandler = aLinkHandler;
    }

    /**
     * Creates the browser, or a message, if there is none.
     */
    public Control createControl(Composite aParent) {

        try {
            browser = new Browser(aParent, SWT.NONE);
        } catch (SWTError e) {
            MarkdownEditorPlugin.getDefault().logError("Could not create the browser of the preview.", e); //$NON-NLS-1$
            Label message = new Label(aParent, SWT.WRAP);
            message.setText(NLS.bind(Messages.Error_No_browser_A, e.getLocalizedMessage()));
            return message;
        }

        browser.addLocationListener(new LocationAdapter() {
            @Override
            public void changing(LocationEvent anEvent) {
                handleLocationChanging(anEvent);
            }
        });
        browser.addProgressListener(new ProgressAdapter() {
            @Override
            public void completed(ProgressEvent anEvent) {
                handlePageLoaded();
            }
        });
        // A link with Ctrl or Shift would open a window of the Internet
        // Explorer
        browser.addOpenWindowListener(event -> event.required = true);
        // "Refresh" in the menu of the Internet Explorer would clear the
        // preview
        browser.addListener(SWT.MenuDetect, event -> event.doit = false);
        // The Internet Explorer can hang the user interface
        IeHangWatchdog.watch(browser);
        browser.setText(createPage());

        return browser;
    }

    /**
     * Displays a document. The scroll position is kept.
     *
     * @param aBody - HTML of the document
     * @param aLineCount - number of lines of the source
     */
    public void setBody(String aBody, int aLineCount) {

        lineCount = aLineCount;
        if (!aBody.equals(body)) {
            body = aBody;
            showBody();
        }
    }

    /**
     * Scrolls to a line of the source.
     *
     * @param aLine - line, starting at 0, with the part of it that is above the
     *        visible area, or <i>END_OF_DOCUMENT</i>
     */
    public void scrollToLine(double aLine) {
        pendingLine = aLine;
        if (isAvailable()) {
            browser.execute("markdownPreview.scrollTo(" + aLine + ", " + lineCount + ");"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
    }

    /**
     * Returns the line of the source, whose text is at the top of the visible
     * area.
     *
     * @return the line as in <i>scrollToLine()</i>
     */
    public double getTopLine() {

        if (isAvailable()) {
            try {
                Object line = browser.evaluate("return markdownPreview.getTopLine(" + lineCount + ");"); //$NON-NLS-1$ //$NON-NLS-2$
                if (line instanceof Number) {
                    return ((Number)line).doubleValue();
                }
            } catch (SWTException e) {
                MarkdownEditorPlugin.getDefault().logError("Could not get the position of the preview.", e); //$NON-NLS-1$
            }
        }

        return pendingLine;
    }

    public void setFocus() {
        if (browser != null && !browser.isDisposed()) {
            browser.setFocus();
        }
    }

    private boolean isAvailable() {
        return isLoaded && !browser.isDisposed();
    }

    private void handlePageLoaded() {
        if (!isLoaded) {
            isLoaded = true;
            showBody();
            scrollToLine(pendingLine);
        }
    }

    private void showBody() {
        if (isAvailable()) {
            browser.execute("markdownPreview.setBody('" + escape(body) + "');"); //$NON-NLS-1$ //$NON-NLS-2$
        }
    }

    private void handleLocationChanging(LocationEvent anEvent) {

        if (!isLoaded) {
            return;
        }

        // The page with its script must never be replaced by another one
        anEvent.doit = false;
        String location = anEvent.location;
        if (location.startsWith(BLANK_PAGE + "#")) { //$NON-NLS-1$
            scrollToAnchor(location.substring(BLANK_PAGE.length() + 1));
        } else if (!location.startsWith(BLANK_PAGE)) {
            // The browser must not wait for the editor, that is opened
            browser.getDisplay().asyncExec(() -> linkHandler.accept(location));
        }
    }

    private void scrollToAnchor(String anEncodedAnchor) {

        String anchor;
        try {
            anchor = URLDecoder.decode(anEncodedAnchor.replace("+", "%2B"), "UTF-8"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        } catch (Exception e) {
            anchor = anEncodedAnchor;
        }

        String script = "var e = document.getElementById('" + escape(anchor) + "') || document.getElementsByName('" + escape(anchor) //$NON-NLS-1$ //$NON-NLS-2$
            + "')[0]; if (e) { e.scrollIntoView(true); }"; //$NON-NLS-1$
        browser.getDisplay().asyncExec(() -> {
            if (isAvailable()) {
                browser.execute(script);
            }
        });
    }

    /** Escapes a text for a string of JavaScript in single quotes. */
    static String escape(String aText) {
        StringBuilder escaped = new StringBuilder(aText.length() + aText.length() / 8);
        for (int i = 0; i < aText.length(); i++) {
            char character = aText.charAt(i);
            if (character == '\'' || character == '\\' || character < ' ' || character == '\u2028' || character == '\u2029') {
                escaped.append(String.format("\\u%04x", (int)character)); //$NON-NLS-1$
            } else {
                escaped.append(character);
            }
        }
        return escaped.toString();
    }

    private String createPage() {
        // Without the meta tag the Internet Explorer runs in the mode of
        // version 7
        return "<!DOCTYPE html>\n<html>\n<head>\n" //$NON-NLS-1$
            + "<meta http-equiv=\"X-UA-Compatible\" content=\"IE=edge\">\n" //$NON-NLS-1$
            + "<meta charset=\"utf-8\">\n" //$NON-NLS-1$
            + "<style>\n" + readFile(STYLE_SHEET) + "</style>\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "<script>\n" + readFile(SCRIPT) + "</script>\n" //$NON-NLS-1$ //$NON-NLS-2$
            + "</head>\n<body>\n</body>\n</html>\n"; //$NON-NLS-1$
    }

    /** Reads a file of the plug-in. */
    private String readFile(String aPath) {
        try (InputStream stream = MarkdownEditorPlugin.getDefault().getBundle().getEntry(aPath).openStream();
            Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            StringBuilder content = new StringBuilder();
            char[] buffer = new char[4096];
            int length;
            while ((length = reader.read(buffer)) > 0) {
                content.append(buffer, 0, length);
            }
            return content.toString();
        } catch (IOException e) {
            MarkdownEditorPlugin.getDefault().logError("Could not read the file of the preview: " + aPath, e); //$NON-NLS-1$
            return ""; //$NON-NLS-1$
        }
    }
}
