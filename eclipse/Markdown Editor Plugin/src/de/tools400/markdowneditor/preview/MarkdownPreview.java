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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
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
 * <p>
 * The browser is Edge, if SWT has it (RDi 9.8 and 9.9) and the WebView2 runtime
 * of Microsoft is installed, else the Internet Explorer. A browser, that the
 * user chose with the property <i>org.eclipse.swt.browser.DefaultType</i>, is
 * kept.
 */
public class MarkdownPreview {

    /** Line number of the end of the document. */
    public static final double END_OF_DOCUMENT = -1;

    /** Location of the page in the Internet Explorer, which gets it as text. */
    private static final String BLANK_PAGE = "about:blank"; //$NON-NLS-1$
    /** File of the page for Edge, in the state location of the plug-in. */
    private static final String PAGE_FILE = "preview.html"; //$NON-NLS-1$
    private static final String STYLE_SHEET = "/css/preview.css"; //$NON-NLS-1$
    private static final String SCRIPT = "/js/preview.js"; //$NON-NLS-1$

    private static final String BROWSER_TYPE_EDGE = "edge"; //$NON-NLS-1$
    private static final String DEFAULT_TYPE_PROPERTY = "org.eclipse.swt.browser.DefaultType"; //$NON-NLS-1$

    /** Edge could not be created once: the Internet Explorer is used. */
    private static boolean isEdgeUnavailable;

    private final Consumer<String> linkHandler;

    private Browser browser;
    /** Location of the page, to which anchors belong. */
    private String pageLocation = BLANK_PAGE;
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

        List<Control> children = Arrays.asList(aParent.getChildren());
        try {
            browser = createBrowser(aParent);
        } catch (SWTError e) {
            disposeNewBrowsers(aParent, children);
            MarkdownEditorPlugin.getDefault().logError("Could not create the browser of the preview.", asLoggable(e)); //$NON-NLS-1$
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
        // A link with Ctrl or Shift would open a window of the browser
        browser.addOpenWindowListener(event -> event.required = true);
        // "Refresh" in the menu of the Internet Explorer would clear the
        // preview. The menu of Edge is blocked by the script of the page.
        browser.addListener(SWT.MenuDetect, event -> event.doit = false);
        // The Internet Explorer can hang the user interface
        IeHangWatchdog.watch(browser);
        loadPage();

        return browser;
    }

    /**
     * Creates Edge, if SWT has it and the user chose no browser, else the
     * Internet Explorer. In SWT of RDi 9.6 the value of <i>SWT.EDGE</i> means
     * another style, therefore the constant is read by reflection.
     */
    private static Browser createBrowser(Composite aParent) {

        int edge = getEdgeStyle();
        if (edge != SWT.NONE && !isEdgeUnavailable) {
            List<Control> children = Arrays.asList(aParent.getChildren());
            try {
                return new Browser(aParent, edge);
            } catch (SWTError e) {
                // For example without the WebView2 runtime
                disposeNewBrowsers(aParent, children);
                isEdgeUnavailable = true;
                MarkdownEditorPlugin.getDefault()
                    .logWarning("Edge could not be created for the preview: " + e.getMessage() + ". The Internet Explorer is used.", null); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }

        return new Browser(aParent, SWT.NONE);
    }

    /**
     * Wraps an error of SWT for the error log: Eclipse asks the user to exit
     * the workbench, if an entry of the error log has an <i>SWTError</i>.
     */
    private static Exception asLoggable(SWTError anError) {
        return new Exception(anError.getMessage(), anError);
    }

    /**
     * Disposes the browser, that could not be created, but stays in its parent:
     * the split pane needs exactly two controls.
     */
    private static void disposeNewBrowsers(Composite aParent, List<Control> someChildren) {
        for (Control child : aParent.getChildren()) {
            if (child instanceof Browser && !someChildren.contains(child)) {
                child.dispose();
            }
        }
    }

    /**
     * @return the style <i>SWT.EDGE</i>, or <i>SWT.NONE</i>, if SWT lacks it or
     *         the user chose a browser
     */
    private static int getEdgeStyle() {

        String type = System.getProperty(DEFAULT_TYPE_PROPERTY);
        if (type != null && !type.trim().isEmpty()) {
            return SWT.NONE;
        }

        try {
            return SWT.class.getField("EDGE").getInt(null); //$NON-NLS-1$
        } catch (ReflectiveOperationException e) {
            return SWT.NONE;
        }
    }

    /**
     * Loads the empty page. Edge gets it as file: a page, that is given as
     * text, may neither show the images of files nor open links to files in
     * Edge.
     */
    private void loadPage() {

        if (BROWSER_TYPE_EDGE.equals(browser.getBrowserType())) {
            Path file = writePage();
            if (file != null) {
                pageLocation = file.toUri().toASCIIString();
                browser.setUrl(pageLocation);
                return;
            }
        }

        pageLocation = BLANK_PAGE;
        browser.setText(createPage());
    }

    /**
     * Writes the page into the state location of the plug-in, if it differs.
     * Another preview could just be loading the file.
     *
     * @return the file, or <code>null</code>, if it could not be written
     */
    private Path writePage() {

        Path file = MarkdownEditorPlugin.getDefault().getStateLocation().append(PAGE_FILE).toFile().toPath();
        byte[] page = createPage().getBytes(StandardCharsets.UTF_8);
        try {
            if (!Files.isRegularFile(file) || !Arrays.equals(Files.readAllBytes(file), page)) {
                Files.write(file, page);
            }
            return file;
        } catch (IOException e) {
            MarkdownEditorPlugin.getDefault().logError("Could not write the page of the preview: " + file, e); //$NON-NLS-1$
            return null;
        }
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
        // Edge scrolls to an anchor itself, without this event
        String location = anEvent.location;
        if (location.startsWith(pageLocation + "#")) { //$NON-NLS-1$
            scrollToAnchor(location.substring(pageLocation.length() + 1));
        } else if (!location.startsWith(pageLocation)) {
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
