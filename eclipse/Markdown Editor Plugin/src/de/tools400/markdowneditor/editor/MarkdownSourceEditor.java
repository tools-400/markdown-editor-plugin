/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.editor;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.jface.resource.ColorRegistry;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IDocumentExtension3;
import org.eclipse.jface.text.ITextViewerExtension;
import org.eclipse.jface.text.IViewportListener;
import org.eclipse.jface.text.JFaceTextUtil;
import org.eclipse.jface.text.rules.FastPartitioner;
import org.eclipse.jface.util.IPropertyChangeListener;
import org.eclipse.jface.util.PropertyChangeEvent;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.ui.IEditorInput;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.editors.text.TextEditor;
import org.eclipse.ui.themes.IThemeManager;

import de.tools400.markdowneditor.preview.MarkdownPreview;
import de.tools400.markdowneditor.syntax.MarkdownPartitionScanner;
import de.tools400.markdowneditor.syntax.MarkdownStyles;

/**
 * The source page: the text editor of Eclipse with syntax coloring.
 */
public class MarkdownSourceEditor extends TextEditor {

    private final MarkdownEditor markdownEditor;
    private final IPropertyChangeListener themeListener = this::handleThemeChanged;

    private MarkdownStyles styles;

    /**
     * @param aMarkdownEditor - editor with this page
     */
    public MarkdownSourceEditor(MarkdownEditor aMarkdownEditor) {
        markdownEditor = aMarkdownEditor;
        PlatformUI.getWorkbench().getThemeManager().addPropertyChangeListener(themeListener);
    }

    /** Called by the constructor of the super class. */
    @Override
    protected void initializeEditor() {
        super.initializeEditor();
        styles = new MarkdownStyles(getColorRegistry());
        setSourceViewerConfiguration(new MarkdownSourceViewerConfiguration(getPreferenceStore(), styles));
    }

    @Override
    public void createPartControl(Composite aParent) {
        super.createPartControl(aParent);
        ((ITextViewerExtension)getSourceViewer()).prependVerifyKeyListener(new TableKeyListener(this, getSourceViewer()));
    }

    @Override
    public void dispose() {
        PlatformUI.getWorkbench().getThemeManager().removePropertyChangeListener(themeListener);
        super.dispose();
    }

    @Override
    protected void doSetInput(IEditorInput anInput) throws CoreException {
        super.doSetInput(anInput);
        IDocument document = anInput == null ? null : getDocumentProvider().getDocument(anInput);
        if (document instanceof IDocumentExtension3) {
            setPartitioner(document, (IDocumentExtension3)document);
        }
    }

    /** Several editors of a file share the document. */
    private void setPartitioner(IDocument aDocument, IDocumentExtension3 aPartitionedDocument) {
        if (aPartitionedDocument.getDocumentPartitioner(MarkdownPartitionScanner.PARTITIONING) == null) {
            FastPartitioner partitioner = new FastPartitioner(new MarkdownPartitionScanner(), new String[] { MarkdownPartitionScanner.CODE_BLOCK });
            // The viewer uses the partitioner as soon as the document has it
            partitioner.connect(aDocument);
            aPartitionedDocument.setDocumentPartitioner(MarkdownPartitionScanner.PARTITIONING, partitioner);
        }
    }

    /**
     * With SWT of Eclipse 4.6 the first call has no effect, if the Internet
     * Explorer of the preview has the focus.
     */
    @Override
    public void setFocus() {
        super.setFocus();
        if (getSourceViewer() != null && !getSourceViewer().getTextWidget().isFocusControl()) {
            super.setFocus();
        }
    }

    /**
     * Adds a listener, that is called when the text is scrolled.
     */
    public void addViewportListener(IViewportListener aListener) {
        getSourceViewer().addViewportListener(aListener);
    }

    /**
     * Returns the line at the top of the visible area.
     *
     * @return line, starting at 0, with the part of it that is above the
     *         visible area, or <i>MarkdownPreview.END_OF_DOCUMENT</i>, if the
     *         text is scrolled to its end
     */
    public double getTopLine() {

        StyledText text = getSourceViewer().getTextWidget();
        int widgetLine = text.getLineIndex(0);
        int top = text.getLinePixel(widgetLine);
        if (widgetLine == 0 && top >= 0) {
            return 0;
        }
        if (text.getLinePixel(text.getLineCount()) <= text.getClientArea().height) {
            return MarkdownPreview.END_OF_DOCUMENT;
        }

        // A wrapped line can be higher than the visible area
        int height = text.getLinePixel(widgetLine + 1) - top;
        double hiddenPart = height > 0 ? Math.max(0, -top / (double)height) : 0;

        return JFaceTextUtil.widgetLine2ModelLine(getSourceViewer(), widgetLine) + hiddenPart;
    }

    /**
     * Closes the editor with this page, e.g. after the file was deleted. The
     * workbench does not know the page itself.
     */
    @Override
    public void close(boolean aSave) {
        getSite().getShell().getDisplay().asyncExec(() -> markdownEditor.getSite().getPage().closeEditor(markdownEditor, aSave));
    }

    private void handleThemeChanged(PropertyChangeEvent anEvent) {
        String property = anEvent.getProperty();
        if (IThemeManager.CHANGE_CURRENT_THEME.equals(property) || property.startsWith(MarkdownStyles.COLOR_PREFIX)) {
            styles.update(getColorRegistry());
            if (getSourceViewer() != null) {
                getSourceViewer().invalidateTextPresentation();
            }
        }
    }

    private ColorRegistry getColorRegistry() {
        return PlatformUI.getWorkbench().getThemeManager().getCurrentTheme().getColorRegistry();
    }
}
