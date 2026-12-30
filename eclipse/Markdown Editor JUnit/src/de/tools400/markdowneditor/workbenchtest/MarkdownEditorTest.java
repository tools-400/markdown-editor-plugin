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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;

import javax.imageio.ImageIO;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IStorage;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.ILogListener;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.Path;
import org.eclipse.core.runtime.Platform;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.resource.ColorRegistry;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.ITextOperationTarget;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.Position;
import org.eclipse.jface.text.source.ISourceViewer;
import org.eclipse.swt.SWT;
import org.eclipse.swt.browser.Browser;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.SashForm;
import org.eclipse.swt.custom.StyleRange;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Decorations;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IActionBars;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IPersistableElement;
import org.eclipse.ui.IStorageEditorInput;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.actions.ActionFactory;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.texteditor.AbstractMarkerAnnotationModel;
import org.eclipse.ui.texteditor.ITextEditor;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import de.tools400.markdowneditor.MarkdownEditorPlugin;
import de.tools400.markdowneditor.Messages;
import de.tools400.markdowneditor.editor.MarkdownEditor;
import de.tools400.markdowneditor.syntax.MarkdownStyles;

/**
 * Tests the editor in the workbench: run as JUnit Plug-in Test.
 */
public class MarkdownEditorTest {

    private static final int TIMEOUT = 15000;
    private static final int IMAGE_WIDTH = 37;

    private static final int SOURCE_TAB = 0;
    private static final int SPLIT_TAB = 1;
    private static final int PREVIEW_TAB = 2;

    private static final String PAGE = "editor.page";
    private static final String ARRANGEMENT = "split.arrangement";
    private static final String RATIO = "split.ratio";
    private static final String EDITOR_ID = "de.tools400.markdowneditor.editor.MarkdownEditor";

    private final List<String> errors = new ArrayList<>();
    private final ILogListener logListener = (status, plugin) -> collectError(status);

    private Listener dialogListener;
    private IProject project;
    private IWorkbenchPage page;

    @Before
    public void setUp() throws Exception {
        Platform.addLogListener(logListener);
        for (String preference : new String[] { PAGE, ARRANGEMENT, RATIO }) {
            getPreferences().setToDefault(preference);
        }
        project = ResourcesPlugin.getWorkspace().getRoot().getProject("Markdown Editor Test Ü");
        if (!project.exists()) {
            project.create(null);
        }
        project.open(null);
        page = PlatformUI.getWorkbench().getActiveWorkbenchWindow().getActivePage();
    }

    @After
    public void tearDown() throws Exception {
        if (dialogListener != null) {
            Display.getCurrent().removeFilter(SWT.Show, dialogListener);
        }
        page.closeAllEditors(false);
        project.delete(true, true, null);
        Platform.removeLogListener(logListener);
        assertEquals("Errors in the log", Collections.emptyList(), errors);
    }

    /**
     * Eclipse catches many exceptions and only logs them. Errors of other
     * plug-ins are ignored.
     */
    private void collectError(IStatus aStatus) {
        if (aStatus.getException() != null) {
            StringWriter trace = new StringWriter();
            aStatus.getException().printStackTrace(new PrintWriter(trace));
            if (trace.toString().contains("at de.tools400.markdowneditor.editor")
                || trace.toString().contains("at de.tools400.markdowneditor.preview")
                || trace.toString().contains("at de.tools400.markdowneditor.syntax")) {
                errors.add(trace.toString());
            }
        }
    }

    @Test
    public void testSourcePage() throws Exception {

        MarkdownEditor editor = openEditor("source.md", "# Übersicht\n\nText\n\n```\ncode\n```\n");
        assertEquals("source.md", editor.getTitle());

        ITextEditor textEditor = editor.getAdapter(ITextEditor.class);
        IDocument document = textEditor.getDocumentProvider().getDocument(textEditor.getEditorInput());
        assertTrue("UTF-8 expected: " + document.get(), document.get().startsWith("# Übersicht"));

        StyledText text = (StyledText)textEditor.getAdapter(Control.class);
        waitFor("Coloring of the heading", () -> text.getStyleRangeAtOffset(2) != null);
        StyleRange heading = text.getStyleRangeAtOffset(2);
        ColorRegistry colors = PlatformUI.getWorkbench().getThemeManager().getCurrentTheme().getColorRegistry();
        assertNotNull(colors.get(MarkdownStyles.COLOR_PREFIX + "heading"));
        assertEquals(colors.get(MarkdownStyles.COLOR_PREFIX + "heading"), heading.foreground);
        assertEquals(SWT.BOLD, heading.fontStyle);
        assertEquals(colors.get(MarkdownStyles.COLOR_PREFIX + "code"), text.getStyleRangeAtOffset(document.get().indexOf("code")).foreground);

        assertFalse(editor.isDirty());
        document.replace(0, 0, "# Größe\n\n");
        assertTrue(editor.isDirty());
        editor.doSave(new NullProgressMonitor());
        assertFalse(editor.isDirty());
        byte[] content = java.nio.file.Files.readAllBytes(project.getFile("source.md").getLocation().toFile().toPath());
        assertTrue(new String(content, StandardCharsets.UTF_8).startsWith("# Größe\n\n# Übersicht"));
    }

    @Test
    public void testPreview() throws Exception {

        project.getFolder("images").create(true, true, null);
        createImage("images/red dot.png", 10);
        StringBuilder markdown = new StringBuilder("# Größe\n\n[Ziel](#das-ziel-äöü) [Datei](other.md)\n\n![dot](images/red%20dot.png)\n\n"
            + "<img src=\"images/red dot.png\">\n\n| A | B |\n|---|---|\n| 1 | 2 |\n\n");
        for (int i = 0; i < 200; i++) {
            markdown.append("Text ").append(i).append("\n\n");
        }
        markdown.append("## Das Ziel äöü\n\n");
        for (int i = 0; i < 200; i++) {
            markdown.append("Text ").append(i).append("\n\n");
        }
        createFile("other.md", "# Other\n");
        MarkdownEditor editor = openEditor("preview.md", markdown.toString());

        Browser browser = showPreview();
        assertFalse("Hidden source", getText(editor).isVisible());
        System.out.println("Browser: " + browser.getBrowserType() + ", " + browser.evaluate("return navigator.userAgent;"));
        waitForScript(browser, "document.images.length == 2 && document.images[0].complete && document.images[1].complete");
        assertEquals("Image of Markdown", IMAGE_WIDTH, number(browser, "document.images[0].naturalWidth"));
        assertEquals("Image of HTML", IMAGE_WIDTH, number(browser, "document.images[1].naturalWidth"));
        assertEquals("Größe", browser.evaluate("return document.getElementsByTagName('h1')[0].innerText;"));
        assertEquals(2, number(browser, "document.getElementsByTagName('td').length"));

        // Link within the document
        assertEquals(0, number(browser, "window.pageYOffset"));
        browser.execute("document.links[0].click();");
        waitForScript(browser, "window.pageYOffset > 1000");
        assertEquals(1, page.getEditorReferences().length);

        // The position is kept after a change
        int position = number(browser, "window.pageYOffset");
        ITextEditor textEditor = editor.getAdapter(ITextEditor.class);
        IDocument document = textEditor.getDocumentProvider().getDocument(textEditor.getEditorInput());
        document.replace(document.getLength(), 0, "\n\nNew text\n");
        waitForScript(browser, "document.body.innerText.indexOf('New text') > 0");
        waitForScript(browser, "Math.abs(window.pageYOffset - " + position + ") < 5");
        editor.doSave(new NullProgressMonitor());

        // Link to another document
        browser.execute("document.links[1].click();");
        waitFor("Editor of the other document", () -> page.getActiveEditor() != null && "other.md".equals(page.getActiveEditor().getTitle()));
        assertTrue(page.getActiveEditor() instanceof MarkdownEditor);
        assertTrue("The preview still displays its document", (Boolean)browser.evaluate("return document.links.length == 2;"));
    }

    @Test
    public void testSplitPage() throws Exception {

        MarkdownEditor editor = openEditor("split.md", createLongText());
        Browser browser = waitForPreview();
        StyledText text = getText(editor);
        assertEquals("Default page", SPLIT_TAB, getTabFolder().getSelectionIndex());
        assertTrue(text.isVisible() && browser.isVisible());
        assertEquals(editor.getAdapter(ITextEditor.class), editor.getSelectedPage());

        // Typing updates the preview without loading the page again
        browser.execute("window.isSamePage = true;");
        getDocument(editor).replace(0, 0, "New text\n\n");
        waitForScript(browser, "document.body.innerText.indexOf('New text') >= 0");
        assertTrue((Boolean)browser.evaluate("return window.isSamePage === true;"));
        getDocument(editor).replace(0, 10, "");
        waitForScript(browser, "document.body.innerText.indexOf('New text') < 0");

        // The preview follows the source
        for (int line : new int[] { 300, 120, 480 }) {
            scrollTo(editor, line);
            waitFor("Preview at line " + line, () -> getFirstHeading(browser) == line);
        }
        scrollTo(editor, text.getLineCount() - 1);
        waitForScript(browser, "window.pageYOffset >= document.documentElement.scrollHeight - document.documentElement.clientHeight - 2");
        scrollTo(editor, 0);
        waitForScript(browser, "window.pageYOffset == 0");

        // Another page displays the same part of the document
        scrollTo(editor, 300);
        waitFor("Preview at line 300", () -> getFirstHeading(browser) == 300);
        selectTab(PREVIEW_TAB);
        assertFalse(text.isVisible());
        waitFor("Wide preview at line 300", () -> getFirstHeading(browser) == 300);
        selectTab(SOURCE_TAB);
        assertFalse(browser.isVisible());
        assertEquals("Position of the source", 300, text.getTopIndex());
        scrollTo(editor, 120);
        selectTab(SPLIT_TAB);
        assertTrue(text.isVisible() && browser.isVisible());
        waitFor("Preview at line 120", () -> getFirstHeading(browser) == 120);
        assertEquals("Position of the source", 120, text.getTopIndex());
    }

    /**
     * Actions like paste and delete must not change the source, while the
     * preview has the focus.
     */
    @Test
    public void testActionsOfPreview() throws Exception {

        MarkdownEditor editor = openEditor("actions.md", "# Actions\n");
        Browser browser = waitForPreview();
        IActionBars actionBars = editor.getEditorSite().getActionBars();
        ITextEditor textEditor = editor.getAdapter(ITextEditor.class);
        assertNotNull(textEditor);
        assertNotNull(actionBars.getGlobalActionHandler(ActionFactory.DELETE.getId()));

        browser.notifyListeners(SWT.Activate, new Event());
        assertNull(actionBars.getGlobalActionHandler(ActionFactory.DELETE.getId()));
        assertNull(actionBars.getGlobalActionHandler(ActionFactory.PASTE.getId()));
        assertEquals("The text editor is available", textEditor, editor.getAdapter(ITextEditor.class));

        getSashForm().getChildren()[0].notifyListeners(SWT.Activate, new Event());
        assertNotNull(actionBars.getGlobalActionHandler(ActionFactory.DELETE.getId()));

        selectTab(PREVIEW_TAB);
        assertNull(actionBars.getGlobalActionHandler(ActionFactory.DELETE.getId()));
        selectTab(SPLIT_TAB);
        assertNotNull(actionBars.getGlobalActionHandler(ActionFactory.DELETE.getId()));
    }

    @Test
    public void testTableKeys() throws Exception {

        MarkdownEditor editor = openEditor("table.md", "# Table\r\n\r\n|A|B|\r\n|---|--:|\r\n|1|2|");
        IDocument document = getDocument(editor);
        String original = document.get();
        StyledText text = getText(editor);
        ITextViewer viewer = (ITextViewer)editor.getAdapter(ITextEditor.class).getAdapter(ITextOperationTarget.class);
        IMarker bookmark = project.getFile("table.md").createMarker(IMarker.BOOKMARK);
        bookmark.setAttribute(IMarker.LINE_NUMBER, 5);
        AbstractMarkerAnnotationModel annotations = (AbstractMarkerAnnotationModel)((ISourceViewer)viewer).getAnnotationModel();
        waitFor("Bookmark", () -> annotations.getMarkerPosition(bookmark) != null);

        // Next cell
        text.setSelection(original.indexOf("1"));
        pressTab(text, SWT.NONE);
        String formatted = "# Table\r\n\r\n| A   |   B |\r\n| --- | --: |\r\n| 1   |   2 |";
        assertEquals(formatted, document.get());
        assertEquals("2", text.getSelectionText());
        Position position = annotations.getMarkerPosition(bookmark);
        assertTrue("The bookmark is kept", position != null && !position.isDeleted());
        assertEquals(4, document.getLineOfOffset(position.getOffset()));

        // New row with the line delimiter of the table
        pressTab(text, SWT.NONE);
        assertEquals(formatted + "\r\n|     |     |", document.get());
        assertEquals(new Point(formatted.length() + 4, 0), viewer.getSelectedRange());

        // Previous cell, then one undo for each change
        pressTab(text, SWT.SHIFT);
        assertEquals("2", text.getSelectionText());
        ((ITextOperationTarget)viewer).doOperation(ITextOperationTarget.UNDO);
        assertEquals(formatted, document.get());
        ((ITextOperationTarget)viewer).doOperation(ITextOperationTarget.UNDO);
        assertEquals(original, document.get());

        // Several lines are indented as usual
        text.setSelection(original.indexOf("|A"), original.length());
        pressTab(text, SWT.NONE);
        assertEquals(original.replace("\r\n|", "\r\n\t|"), document.get());
        ((ITextOperationTarget)viewer).doOperation(ITextOperationTarget.UNDO);
        assertEquals(original, document.get());

        // Outside of a table, and in a code block
        text.setSelection(2);
        pressTab(text, SWT.NONE);
        assertTrue(document.get().startsWith("# \tTable"));
        String code = "```\n| A | B |\n|---|---|\n```\n";
        document.set(code);
        text.setSelection(code.indexOf("A"));
        pressTab(text, SWT.NONE);
        assertEquals(code.replace("A", "\tA"), document.get());
    }

    /**
     * Sends the events of the Tab key. The first one tells, whether the key
     * moves the focus to another control: then the text would not get it. A
     * StyledText lets Shift+Tab do that, the viewer of Eclipse does not.
     */
    private void pressTab(StyledText aText, int aModifier) {
        Event traverse = new Event();
        traverse.detail = aModifier == SWT.SHIFT ? SWT.TRAVERSE_TAB_PREVIOUS : SWT.TRAVERSE_TAB_NEXT;
        traverse.character = SWT.TAB;
        traverse.keyCode = SWT.TAB;
        traverse.stateMask = aModifier;
        // As in Windows: the text field asks for the Tab key
        traverse.doit = false;
        aText.notifyListeners(SWT.Traverse, traverse);
        assertFalse("The key leaves the source", traverse.doit);

        Event event = new Event();
        event.character = SWT.TAB;
        event.keyCode = SWT.TAB;
        event.stateMask = aModifier;
        aText.notifyListeners(SWT.KeyDown, event);
    }

    /** The folder of the project has an umlaut, too. */
    @Test
    public void testLinksToFiles() throws Exception {
        assertLinkOpens("[a](plain.md)", "plain.md");
        assertLinkOpens("[a](anchor.md#chapter)", "anchor.md");
        assertLinkOpens("[a](größe.md)", "größe.md");
        assertLinkOpens("[a](L%C3%A4nge.md#größe)", "Länge.md");
        assertLinkOpens("[a](a%20[1].md)", "a [1].md");
        assertLinkOpens("[a](C%23.md)", "C#.md");
    }

    /**
     * A revision of the history of Git has no file. Edge would resolve a
     * relative link against the page of the preview and open another file.
     */
    @Test
    public void testRelativeLinkOfDocumentWithoutFile() throws Exception {

        IEditorPart editor = page.openEditor(new StorageInput("revision.md", "# Revision\n\n[a](other.md) [b](../other.md) [c](/other.md)\n"),
            EDITOR_ID);
        assertTrue("Default editor: " + editor.getClass().getName(), editor instanceof MarkdownEditor);
        Browser browser = waitForPreview();
        assertEquals("Links", Double.valueOf(0), browser.evaluate("return document.links.length;"));

        List<String> dialogs = closeDialogs();
        browser.execute("var a = document.getElementsByTagName('a'); for (var i = 0; i < a.length; i++) { a[i].click(); }");
        processEvents(2000);
        assertEquals("Dialogs", Collections.emptyList(), dialogs);
        assertEquals("revision.md", page.getActiveEditor().getTitle());
    }

    private void assertLinkOpens(String aLink, String aFileName) throws Exception {

        createFile(aFileName, "# Target\n");
        openEditor("start.md", "# Start\n\n" + aLink + "\n");
        Browser browser = waitForPreview();

        List<String> dialogs = closeDialogs();
        browser.execute("document.links[0].click();");
        waitFor("Editor of " + aFileName, () -> !dialogs.isEmpty() || aFileName.equals(page.getActiveEditor().getTitle()));
        assertEquals(aLink, Collections.emptyList(), dialogs);

        page.closeAllEditors(false);
        project.getFile("start.md").delete(true, null);
    }

    /**
     * Closes all dialogs up to the end of the test: they would wait for the
     * user.
     *
     * @return titles of the dialogs, that were closed
     */
    private List<String> closeDialogs() {
        List<String> dialogs = new ArrayList<>();
        if (dialogListener != null) {
            Display.getCurrent().removeFilter(SWT.Show, dialogListener);
        }
        dialogListener = event -> {
            if (event.widget instanceof Shell && ((Shell)event.widget).getParent() != null) {
                Shell shell = (Shell)event.widget;
                dialogs.add(shell.getText());
                shell.getDisplay().asyncExec(shell::close);
            }
        };
        Display.getCurrent().addFilter(SWT.Show, dialogListener);
        return dialogs;
    }

    @Test
    public void testImages() throws Exception {

        String[] names = { "größe.png", "a [1].png", "100%.png" };
        project.getFolder("images").create(true, true, null);
        for (String name : names) {
            createImage("images/" + name, 10);
        }
        openEditor("images.md", "# Images\n\n![](images/größe.png) ![](images/gr%C3%B6%C3%9Fe.png) ![](images/a%20[1].png) ![](images/100%.png)"
            + " ![](images/größe.png?raw=true)\n\n<img src=\"images/gr&ouml;&szlig;e.png\">\n");

        Browser browser = waitForPreview();
        assertEquals(6, number(browser, "document.images.length"));
        for (int i = 0; i < 6; i++) {
            waitForScript(browser, "document.images[" + i + "].naturalWidth == " + IMAGE_WIDTH);
        }
    }

    /** Nothing can replace the page or open a browser window. */
    @Test
    public void testPageIsKept() throws Exception {

        MarkdownEditor editor = openEditor("kept.md", "# Kept\n\n[a](#b)\n");
        Browser browser = waitForPreview();
        browser.execute("document.links[0].href = '';");
        browser.execute("document.links[0].click();");
        browser.execute("window.location.href = 'about:blank';");
        browser.execute("window.open('about:blank');");
        processEvents(1000);
        getDocument(editor).replace(0, 0, "New text\n\n");
        waitForScript(browser, "document.body.innerText.indexOf('New text') >= 0");

        Event event = new Event();
        event.doit = true;
        browser.notifyListeners(SWT.MenuDetect, event);
        assertFalse("Menu of the browser", event.doit);
    }

    /** Without its images the page is smaller than the window. */
    @Test
    public void testLateImages() throws Exception {

        project.getFolder("images").create(true, true, null);
        createImage("images/tall.png", 3000);
        MarkdownEditor editor = openEditor("late.md",
            "# Late\n\n![](images/tall.png)\n\n## Target\n" + String.join("", Collections.nCopies(200, "\n")) + "End\n");
        Browser browser = waitForPreview();
        browser.execute("window.url = document.images[0].src; document.images[0].removeAttribute('src');");
        scrollTo(editor, 4);
        processEvents(500);
        assertEquals(0, number(browser, "window.pageYOffset"));

        browser.execute("document.images[0].src = window.url;");
        waitForScript(browser, "document.images[0].naturalHeight == 3000 && window.pageYOffset > 1000");
    }

    /**
     * Neither the process may end nor may Eclipse recommend to exit, and the
     * source must be available.
     */
    @Test
    public void testDeeplyNestedDocument() throws Exception {

        List<String> dialogs = closeDialogs();
        MarkdownEditor editor = openEditor("nested.md", nest("- ", 500));
        assertTrue(getText(editor).isVisible());
        waitForScript(getBrowser(), "document.body.innerText.indexOf('x') >= 0");

        // Displayed or not: it depends on the Java of RDi
        getDocument(editor).set("- y\n");
        waitForScript(getBrowser(), "document.body.innerText.indexOf('y') >= 0");
        getDocument(editor).set(nest("- ", 10000));
        waitForScript(getBrowser(),
            "document.body.innerText.indexOf('x') >= 0 || document.body.innerText.indexOf('" + Messages.Error_Nested_too_deeply + "') >= 0");

        String[] parts = { "<div>", "<tr><li><dd></tr>", "<table><tr><td>" };
        for (int i = 0; i < parts.length; i++) {
            getDocument(editor).set("# Part " + i + "\n\n<div>" + nest(parts[i], 3000));
            waitForScript(getBrowser(),
                "document.getElementsByTagName('h1').length == 1 && document.getElementsByTagName('h1')[0].innerText == 'Part " + i
                    + "' && document.body.innerText.indexOf('x') >= 0");
        }

        // The library gives up
        getDocument(editor).set("<div>" + nest("<p><b><div>", 1000));
        waitForScript(getBrowser(), "document.body.innerText.indexOf('" + Messages.Error_Nested_too_deeply + "') >= 0");

        getDocument(editor).set("# Nested\n");
        waitForPreview();
        processEvents(500);
        assertEquals("Eclipse must not recommend to exit", Collections.emptyList(), dialogs);
        assertEquals("Nothing in the log", Collections.emptyList(), errors);
    }

    private String nest(String aPart, int aCount) {
        return String.join("", Collections.nCopies(aCount, aPart)) + "x\n";
    }

    @Test
    public void testNoWidgetsLeft() throws Exception {
        int menus = getArrangementMenus();
        for (int i = 0; i < 3; i++) {
            openEditor("menu" + i + ".md", "# Menu\n");
            assertEquals(menus + 1, getArrangementMenus());
            page.closeAllEditors(false);
        }
        assertEquals(menus, getArrangementMenus());
    }

    /** A menu belongs to the window, but SWT has no public list of them. */
    private int getArrangementMenus() throws Exception {
        Field field = Decorations.class.getDeclaredField("menus");
        field.setAccessible(true);
        Menu[] menus = (Menu[])field.get(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell());
        int count = 0;
        for (Menu menu : menus == null ? new Menu[0] : menus) {
            if (menu != null && !menu.isDisposed() && menu.getItemCount() > 0
                && Messages.Label_Arrangement_automatic.equals(menu.getItem(0).getText())) {
                count++;
            }
        }
        return count;
    }

    private void processEvents(int aDuration) throws Exception {
        long end = System.currentTimeMillis() + aDuration;
        waitFor("", () -> System.currentTimeMillis() >= end);
    }

    /** Needs the focus: ignored, if the user works in another window. */
    @Test
    public void testFocus() throws Exception {

        MarkdownEditor editor = openEditor("focus.md", "# Focus\n");
        Browser browser = waitForPreview();
        StyledText text = getText(editor);
        assumeTrue("The window of the test is not active", Display.getCurrent().getActiveShell() != null);
        waitFor("Focus of the source", text::isFocusControl);

        getDocument(editor).replace(0, 0, "Typed ");
        waitForScript(browser, "document.body.innerText.indexOf('Typed') >= 0");
        assertTrue("The preview took the focus", text.isFocusControl());

        browser.setFocus();
        waitFor("Focus of the preview", () -> !text.isFocusControl());
        editor.setFocus();
        assertFalse("The preview keeps the focus", text.isFocusControl());

        editor.getAdapter(ITextEditor.class).setFocus();
        waitFor("Focus of the source after the preview", text::isFocusControl);

        selectTab(PREVIEW_TAB);
        editor.setFocus();
        waitFor("No focus for the hidden source", () -> !text.isFocusControl());
        assertFalse(isInSource(Display.getCurrent().getFocusControl(), text));
    }

    @Test
    public void testArrangement() throws Exception {

        openEditor("arrangement.md", "# Arrangement\n");
        SashForm sashForm = getSashForm();
        Rectangle bounds = sashForm.getBounds();
        sashForm.setSize(2500, bounds.height);
        assertEquals("Wide", SWT.HORIZONTAL, sashForm.getOrientation());
        sashForm.setSize(400, bounds.height);
        assertEquals("Narrow", SWT.VERTICAL, sashForm.getOrientation());
        sashForm.setSize(2500, bounds.height);
        assertEquals("Wide again", SWT.HORIZONTAL, sashForm.getOrientation());
        sashForm.setWeights(new int[] { 300, 700 });
        page.closeAllEditors(false);

        getPreferences().setValue(ARRANGEMENT, "STACKED");
        openEditor("arrangement2.md", "# Arrangement\n");
        sashForm = getSashForm();
        sashForm.setSize(2500, bounds.height);
        assertEquals("Stacked", SWT.VERTICAL, sashForm.getOrientation());
        int[] weights = sashForm.getWeights();
        assertEquals("Stored position of the sash", 0.3, weights[0] / (double)(weights[0] + weights[1]), 0.01);
        page.closeAllEditors(false);

        getPreferences().setValue(ARRANGEMENT, "SIDE_BY_SIDE");
        openEditor("arrangement3.md", "# Arrangement\n");
        sashForm = getSashForm();
        sashForm.setSize(400, bounds.height);
        assertEquals("Side by side", SWT.HORIZONTAL, sashForm.getOrientation());
    }

    @Test
    public void testStoredPage() throws Exception {

        openEditor("page1.md", "# Page\n");
        selectTab(PREVIEW_TAB);
        page.closeAllEditors(false);

        MarkdownEditor editor = openEditor("page2.md", "# Page\n\nText\n");
        assertEquals("Page of the last editor", PREVIEW_TAB, getTabFolder().getSelectionIndex());

        // A marker needs the source, but is no choice of the user
        IMarker marker = project.getFile("page2.md").createMarker(IMarker.TEXT);
        marker.setAttribute(IMarker.LINE_NUMBER, 3);
        editor.gotoMarker(marker);
        assertEquals(SOURCE_TAB, getTabFolder().getSelectionIndex());
        assertEquals(2, getText(editor).getLineAtOffset(getText(editor).getCaretOffset()));
        assertEquals("preview", getPreferences().getString(PAGE));

        selectTab(SPLIT_TAB);
        marker.setAttribute(IMarker.LINE_NUMBER, 1);
        editor.gotoMarker(marker);
        assertEquals("The marker is visible on the split page", SPLIT_TAB, getTabFolder().getSelectionIndex());
        assertEquals(0, getText(editor).getLineAtOffset(getText(editor).getCaretOffset()));
    }

    @Test
    public void testRenameAndDelete() throws Exception {

        MarkdownEditor editor = openEditor("old.md", "# Old\n");
        project.getFile("old.md").move(new Path("new.md"), true, null);
        waitFor("New title", () -> "new.md".equals(editor.getTitle()));
        assertEquals(project.getFile("new.md"), editor.getEditorInput().getAdapter(IFile.class));
        StyledText text = (StyledText)editor.getAdapter(ITextEditor.class).getAdapter(Control.class);
        waitFor("Coloring after the renaming", () -> text.getStyleRangeAtOffset(2) != null);

        project.getFile("new.md").delete(true, null);
        waitFor("Closed editor", () -> page.getEditorReferences().length == 0);
    }

    private MarkdownEditor openEditor(String aName, String someText) throws Exception {
        IEditorPart editor = IDE.openEditor(page, createFile(aName, someText));
        assertTrue("Default editor: " + editor.getClass().getName(), editor instanceof MarkdownEditor);
        return (MarkdownEditor)editor;
    }

    private IFile createFile(String aName, String someText) throws Exception {
        IFile file = project.getFile(aName);
        file.create(new ByteArrayInputStream(someText.getBytes(StandardCharsets.UTF_8)), true, null);
        return file;
    }

    private void createImage(String aPath, int aHeight) throws Exception {
        ByteArrayOutputStream image = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(IMAGE_WIDTH, aHeight, BufferedImage.TYPE_INT_RGB), "png", image);
        project.getFile(aPath).create(new ByteArrayInputStream(image.toByteArray()), true, null);
    }

    private Browser showPreview() throws Exception {
        selectTab(PREVIEW_TAB);
        return waitForPreview();
    }

    private Browser waitForPreview() throws Exception {
        Browser browser = getBrowser();
        waitForScript(browser, "document.readyState == 'complete' && document.getElementsByTagName('h1').length > 0");
        return browser;
    }

    private Browser getBrowser() {
        return find(PlatformUI.getWorkbench().getActiveWorkbenchWindow().getShell(), Browser.class);
    }

    private SashForm getSashForm() {
        return (SashForm)getBrowser().getParent();
    }

    private CTabFolder getTabFolder() {
        return (CTabFolder)getSashForm().getParent();
    }

    /** Selects a tab like a click of the user. */
    private void selectTab(int anIndex) {
        CTabFolder folder = getTabFolder();
        folder.setSelection(anIndex);
        Event event = new Event();
        event.item = folder.getItem(anIndex);
        folder.notifyListeners(SWT.Selection, event);
    }

    private StyledText getText(MarkdownEditor anEditor) {
        return (StyledText)anEditor.getAdapter(ITextEditor.class).getAdapter(Control.class);
    }

    private boolean isInSource(Control aControl, StyledText aText) {
        for (Control control = aText; control != null && !(control instanceof SashForm); control = control.getParent()) {
            if (control == aControl) {
                return true;
            }
        }
        return false;
    }

    /** Scrolls the source with the viewer, which tells it to its listeners. */
    private void scrollTo(MarkdownEditor anEditor, int aLine) {
        ((ITextViewer)anEditor.getAdapter(ITextEditor.class).getAdapter(ITextOperationTarget.class)).setTopIndex(aLine);
    }

    private IDocument getDocument(MarkdownEditor anEditor) {
        ITextEditor textEditor = anEditor.getAdapter(ITextEditor.class);
        return textEditor.getDocumentProvider().getDocument(textEditor.getEditorInput());
    }

    private IPreferenceStore getPreferences() {
        return MarkdownEditorPlugin.getDefault().getPreferenceStore();
    }

    /** A document, whose headings have the number of their line as text. */
    private String createLongText() {
        StringBuilder text = new StringBuilder();
        for (int line = 0; line < 600; line += 6) {
            text.append("# Line ").append(line).append("\n\nText **bold**\n\n- Item\n\n");
        }
        return text.toString();
    }

    /** Returns the line of the first heading in the visible area. */
    private int getFirstHeading(Browser aBrowser) {
        return number(aBrowser, "(function () { var h = document.getElementsByTagName('h1'); for (var i = 0; i < h.length; i++) {"
            + " if (h[i].getBoundingClientRect().top >= -2) { return parseInt(h[i].innerText.substring(5), 10); } } return -1; }())");
    }

    private <T extends Control> T find(Composite aParent, Class<T> aClass) {
        for (Control control : aParent.getChildren()) {
            if (aClass.isInstance(control) && control.getParent() instanceof SashForm) {
                return aClass.cast(control);
            }
            if (control instanceof Composite) {
                T child = find((Composite)control, aClass);
                if (child != null) {
                    return child;
                }
            }
        }
        return null;
    }

    private int number(Browser aBrowser, String anExpression) {
        return ((Number)aBrowser.evaluate("return " + anExpression + ";")).intValue();
    }

    private void waitForScript(Browser aBrowser, String aCondition) throws Exception {
        waitFor(aCondition, () -> {
            try {
                return Boolean.TRUE.equals(aBrowser.evaluate("return " + aCondition + ";"));
            } catch (Exception e) {
                return false;
            }
        });
    }

    private void waitFor(String aDescription, BooleanSupplier aCondition) throws Exception {
        long end = System.currentTimeMillis() + TIMEOUT;
        while (!aCondition.getAsBoolean()) {
            assertTrue("Timeout: " + aDescription, System.currentTimeMillis() < end);
            while (Display.getCurrent().readAndDispatch()) {
                // handle all events
            }
            Thread.sleep(20);
        }
    }

    /** Document without a file, like a revision of the history of Git. */
    private static class StorageInput implements IStorageEditorInput {

        private final String name;
        private final String text;

        StorageInput(String aName, String someText) {
            name = aName;
            text = someText;
        }

        @Override
        public IStorage getStorage() {
            return new IStorage() {
                @Override
                public InputStream getContents() {
                    return new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8));
                }

                @Override
                public IPath getFullPath() {
                    return null;
                }

                @Override
                public String getName() {
                    return name;
                }

                @Override
                public boolean isReadOnly() {
                    return true;
                }

                @Override
                public <T> T getAdapter(Class<T> anAdapter) {
                    return null;
                }
            };
        }

        @Override
        public boolean exists() {
            return false;
        }

        @Override
        public ImageDescriptor getImageDescriptor() {
            return null;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public IPersistableElement getPersistable() {
            return null;
        }

        @Override
        public String getToolTipText() {
            return name;
        }

        @Override
        public <T> T getAdapter(Class<T> anAdapter) {
            return null;
        }
    }
}
