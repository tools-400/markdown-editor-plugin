/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.editor;

import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.presentation.IPresentationReconciler;
import org.eclipse.jface.text.presentation.PresentationReconciler;
import org.eclipse.jface.text.rules.DefaultDamagerRepairer;
import org.eclipse.jface.text.rules.ITokenScanner;
import org.eclipse.jface.text.rules.RuleBasedScanner;
import org.eclipse.jface.text.source.ISourceViewer;
import org.eclipse.ui.editors.text.TextSourceViewerConfiguration;

import de.tools400.markdowneditor.syntax.MarkdownPartitionScanner;
import de.tools400.markdowneditor.syntax.MarkdownStyles;
import de.tools400.markdowneditor.syntax.MarkdownTokenScanner;
import de.tools400.markdowneditor.syntax.MarkdownTokenType;

/**
 * Adds the syntax coloring to the text editor of Eclipse.
 */
public class MarkdownSourceViewerConfiguration extends TextSourceViewerConfiguration {

    private final MarkdownStyles styles;

    public MarkdownSourceViewerConfiguration(IPreferenceStore aPreferenceStore, MarkdownStyles someStyles) {
        super(aPreferenceStore);
        styles = someStyles;
    }

    @Override
    public String getConfiguredDocumentPartitioning(ISourceViewer aSourceViewer) {
        return MarkdownPartitionScanner.PARTITIONING;
    }

    @Override
    public String[] getConfiguredContentTypes(ISourceViewer aSourceViewer) {
        return new String[] { IDocument.DEFAULT_CONTENT_TYPE, MarkdownPartitionScanner.CODE_BLOCK };
    }

    @Override
    public IPresentationReconciler getPresentationReconciler(ISourceViewer aSourceViewer) {

        RuleBasedScanner codeScanner = new RuleBasedScanner();
        codeScanner.setDefaultReturnToken(styles.getTokens().get(MarkdownTokenType.CODE));

        PresentationReconciler reconciler = new PresentationReconciler();
        reconciler.setDocumentPartitioning(getConfiguredDocumentPartitioning(aSourceViewer));
        setScanner(reconciler, new MarkdownTokenScanner(styles.getTokens()), IDocument.DEFAULT_CONTENT_TYPE);
        setScanner(reconciler, codeScanner, MarkdownPartitionScanner.CODE_BLOCK);

        return reconciler;
    }

    private void setScanner(PresentationReconciler aReconciler, ITokenScanner aScanner, String aContentType) {
        DefaultDamagerRepairer damagerRepairer = new DefaultDamagerRepairer(aScanner);
        aReconciler.setDamager(damagerRepairer, aContentType);
        aReconciler.setRepairer(damagerRepairer, aContentType);
    }
}
