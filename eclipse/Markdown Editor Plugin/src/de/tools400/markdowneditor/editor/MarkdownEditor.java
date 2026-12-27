/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.editor;

import java.net.URI;
import java.util.Arrays;
import java.util.List;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.text.DocumentEvent;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IDocumentListener;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.widgets.Control;
import org.eclipse.ui.IEditorActionBarContributor;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IEditorSite;
import org.eclipse.ui.IURIEditorInput;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.ide.IGotoMarker;
import org.eclipse.ui.ide.ResourceUtil;
import org.eclipse.ui.part.MultiPageEditorPart;
import org.eclipse.ui.texteditor.ITextEditor;

import de.tools400.markdowneditor.MarkdownEditorPlugin;
import de.tools400.markdowneditor.Messages;
import de.tools400.markdowneditor.preview.LinkOpener;
import de.tools400.markdowneditor.preview.MarkdownPreview;
import de.tools400.markdowneditor.preview.MarkdownRenderer;

/**
 * Editor for Markdown files with three pages: the source, the source with the
 * preview, and the preview. All pages display the same split pane, which hides
 * the source or the preview.
 */
public class MarkdownEditor extends MultiPageEditorPart implements IGotoMarker {

    private static final int NO_PAGE = -1;
    private static final int SOURCE_PAGE = 0;
    private static final int SPLIT_PAGE = 1;
    private static final int PREVIEW_PAGE = 2;

    /** The page, that a new editor displays. */
    private static final String PREFERENCE_PAGE = "editor.page"; //$NON-NLS-1$

    /** Values of the preference, in the order of the pages. */
    private static final List<String> PAGE_NAMES = Arrays.asList("source", "split", "preview"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$

    private static final int MIN_REFRESH_DELAY = 300;
    private static final int SCROLL_DELAY = 40;

    private final IDocumentListener documentListener = new IDocumentListener() {
        @Override
        public void documentAboutToBeChanged(DocumentEvent anEvent) {
            // nothing to do
        }

        @Override
        public void documentChanged(DocumentEvent anEvent) {
            schedulePreview();
        }
    };
    private final Runnable previewUpdater = this::updatePreview;
    private final Runnable previewScroller = this::scrollPreview;
    private final MarkdownRenderer renderer = new MarkdownRenderer();

    private MarkdownSourceEditor sourceEditor;
    private MarkdownPreview preview;
    private SplitPane splitPane;
    private IDocument document;

    private int displayedPage = NO_PAGE;
    /** The preview of the split page has the focus. */
    private boolean isPreviewActive;
    private boolean isPageStored = true;
    /** Line of the source, to which the preview was scrolled. */
    private double scrolledLine;
    private int refreshDelay = MIN_REFRESH_DELAY;

    @Override
    public void init(IEditorSite aSite, IEditorInput anInput) throws PartInitException {
        super.init(aSite, anInput);
        updateTitle();
    }

    @Override
    protected void createPages() {

        CTabFolder folder = (CTabFolder)getContainer();
        splitPane = new SplitPane(folder, getPreferenceStore());
        preview = new MarkdownPreview(new LinkOpener(getSite().getPage())::open);
        sourceEditor = new MarkdownSourceEditor(this);

        try {
            addPage(sourceEditor, getEditorInput());
        } catch (PartInitException e) {
            throw new IllegalStateException(e);
        }

        Control sourceControl = getControl(SOURCE_PAGE);
        sourceControl.setParent(splitPane.getControl());
        sourceControl.addListener(SWT.Activate, event -> setPreviewActive(false));
        Control previewControl = preview.createControl(splitPane.getControl());
        previewControl.addListener(SWT.Activate, event -> setPreviewActive(true));
        splitPane.setControls(sourceControl, previewControl, sourceEditor.getAdapter(Control.class));

        setControl(SOURCE_PAGE, splitPane.getControl());
        // The tab hides the control that it had before
        sourceControl.setVisible(true);
        addPage(splitPane.getControl());
        addPage(splitPane.getControl());
        setPageText(SOURCE_PAGE, Messages.Label_Source);
        setPageText(SPLIT_PAGE, Messages.Label_Split);
        setPageText(PREVIEW_PAGE, Messages.Label_Preview);

        sourceEditor.addViewportListener(position -> scheduleScrolling());
        connectDocument();

        int page = PAGE_NAMES.indexOf(getPreferenceStore().getString(PREFERENCE_PAGE));
        setActivePageWithoutStoring(page < 0 ? SPLIT_PAGE : page);
    }

    @Override
    public void dispose() {
        disconnectDocument();
        super.dispose();
    }

    /**
     * On the split page the source is the active editor, unless the preview has
     * the focus. The actions and keys of the text editor depend on it.
     */
    @Override
    protected IEditorPart getEditor(int aPageIndex) {
        if (aPageIndex == SPLIT_PAGE) {
            return isPreviewActive ? null : sourceEditor;
        }
        return super.getEditor(aPageIndex);
    }

    @Override
    protected void pageChange(int aNewPageIndex) {

        boolean isPreviewVisibleBefore = isPreviewVisible();
        double previewLine = isPreviewVisibleBefore ? preview.getTopLine() : 0;
        double sourceLine = displayedPage == PREVIEW_PAGE ? scrolledLine : sourceEditor.getTopLine();

        isPreviewActive = false;
        displayedPage = aNewPageIndex;
        splitPane.show(aNewPageIndex != PREVIEW_PAGE, aNewPageIndex != SOURCE_PAGE);
        super.pageChange(aNewPageIndex);

        if (isPreviewVisible()) {
            updatePreview();
            if (isPreviewVisibleBefore) {
                // The text has another position, because the width changed
                preview.scrollToLine(previewLine);
            } else if (sourceLine != scrolledLine) {
                scrollPreview(sourceLine);
            }
        }

        if (isPageStored) {
            getPreferenceStore().setValue(PREFERENCE_PAGE, PAGE_NAMES.get(aNewPageIndex));
        }
    }

    @Override
    public void setFocus() {
        if (isPreviewActive) {
            preview.setFocus();
        } else {
            super.setFocus();
        }
    }

    /** The source page got another input, e.g. after its file was renamed. */
    @Override
    protected void handlePropertyChange(int aPropertyId) {
        if (sourceEditor != null && aPropertyId == PROP_INPUT && !sourceEditor.getEditorInput().equals(getEditorInput())) {
            setInputOfSourceEditor();
        }
        super.handlePropertyChange(aPropertyId);
    }

    @Override
    public void doSave(IProgressMonitor aMonitor) {
        sourceEditor.doSave(aMonitor);
    }

    @Override
    public void doSaveAs() {
        sourceEditor.doSaveAs();
        setInputOfSourceEditor();
    }

    @Override
    public boolean isSaveAsAllowed() {
        return sourceEditor != null && sourceEditor.isSaveAsAllowed();
    }

    @Override
    public void gotoMarker(IMarker aMarker) {
        if (displayedPage == PREVIEW_PAGE) {
            setActivePageWithoutStoring(SOURCE_PAGE);
        }
        setPreviewActive(false);
        IDE.gotoMarker(sourceEditor, aMarker);
    }

    /** The text editor is available, too, when the preview is displayed. */
    @Override
    public <T> T getAdapter(Class<T> anAdapter) {
        if (sourceEditor != null && anAdapter.isAssignableFrom(MarkdownSourceEditor.class) && ITextEditor.class.isAssignableFrom(anAdapter)) {
            return anAdapter.cast(sourceEditor);
        }
        return super.getAdapter(anAdapter);
    }

    /** The user did not select the page: it is not the one of new editors. */
    private void setActivePageWithoutStoring(int aPageIndex) {
        isPageStored = false;
        try {
            setActivePage(aPageIndex);
        } finally {
            isPageStored = true;
        }
    }

    /**
     * The focus moved to the other half of the split page. The actions of the
     * text editor, e.g. paste and delete, must not change the source, while the
     * preview has the focus.
     */
    private void setPreviewActive(boolean anIsPreviewActive) {

        if (displayedPage != SPLIT_PAGE || isPreviewActive == anIsPreviewActive) {
            return;
        }

        isPreviewActive = anIsPreviewActive;
        deactivateSite(true, false);
        IEditorActionBarContributor contributor = getEditorSite().getActionBarContributor();
        if (contributor instanceof MarkdownEditorContributor) {
            ((MarkdownEditorContributor)contributor).setActivePage(getActiveEditor());
        }
        activateSite();
    }

    private void setInputOfSourceEditor() {
        setInputWithNotify(sourceEditor.getEditorInput());
        updateTitle();
        connectDocument();
        schedulePreview();
    }

    private void updateTitle() {
        setPartName(getEditorInput().getName());
        setTitleToolTip(getEditorInput().getToolTipText());
    }

    private void connectDocument() {
        disconnectDocument();
        document = sourceEditor.getDocumentProvider().getDocument(sourceEditor.getEditorInput());
        if (document != null) {
            document.addDocumentListener(documentListener);
        }
    }

    private void disconnectDocument() {
        if (document != null) {
            document.removeDocumentListener(documentListener);
            document = null;
        }
    }

    private boolean isPreviewVisible() {
        return displayedPage == SPLIT_PAGE || displayedPage == PREVIEW_PAGE;
    }

    /**
     * Updates the preview, if it is displayed, as soon as the user stops
     * typing. Another program or thread can change the document, too.
     */
    private void schedulePreview() {
        if (getContainer() != null && !getContainer().isDisposed()) {
            getContainer().getDisplay().asyncExec(() -> {
                if (!getContainer().isDisposed() && isPreviewVisible()) {
                    getContainer().getDisplay().timerExec(refreshDelay, previewUpdater);
                }
            });
        }
    }

    private void updatePreview() {

        if (document == null || getContainer().isDisposed()) {
            return;
        }

        long start = System.nanoTime();
        preview.setBody(render(document.get()), document.getNumberOfLines());
        // Typing must stay fluent in large documents
        refreshDelay = Math.max(MIN_REFRESH_DELAY, (int)((System.nanoTime() - start) / 1000000) * 3);

        scheduleScrolling();
    }

    /**
     * Converts the document to HTML, or to a message, if this is not possible.
     */
    private String render(String someMarkdown) {
        String html = renderer.render(someMarkdown, getDocumentUri());
        return html == null ? "<p>" + Messages.Error_Nested_too_deeply + "</p>" : html; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private void scheduleScrolling() {
        if (displayedPage == SPLIT_PAGE && !getContainer().isDisposed()) {
            getContainer().getDisplay().timerExec(SCROLL_DELAY, previewScroller);
        }
    }

    /** Scrolls the preview to the visible part of the source. */
    private void scrollPreview() {
        if (displayedPage == SPLIT_PAGE && !getContainer().isDisposed()) {
            double line = sourceEditor.getTopLine();
            if (line != scrolledLine) {
                scrollPreview(line);
            }
        }
    }

    private void scrollPreview(double aLine) {
        scrolledLine = aLine;
        preview.scrollToLine(aLine);
    }

    private URI getDocumentUri() {

        IEditorInput input = getEditorInput();
        IFile file = ResourceUtil.getFile(input);
        if (file != null) {
            return file.getLocationURI();
        }

        return input instanceof IURIEditorInput ? ((IURIEditorInput)input).getURI() : null;
    }

    private IPreferenceStore getPreferenceStore() {
        return MarkdownEditorPlugin.getDefault().getPreferenceStore();
    }
}
