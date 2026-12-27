/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.editor;

import org.eclipse.ui.IActionBars;
import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.editors.text.TextEditorActionContributor;
import org.eclipse.ui.part.MultiPageEditorActionBarContributor;

/**
 * Provides the menus, tool bars and status fields of the text editor, as long
 * as the source page is active.
 */
public class MarkdownEditorContributor extends MultiPageEditorActionBarContributor {

    private final TextEditorActionContributor textEditorContributor = new TextEditorActionContributor();

    @Override
    public void init(IActionBars someBars, IWorkbenchPage aPage) {
        super.init(someBars, aPage);
        textEditorContributor.init(someBars, aPage);
    }

    @Override
    public void setActivePage(IEditorPart anEditor) {
        textEditorContributor.setActiveEditor(anEditor);
        getActionBars().updateActionBars();
    }

    @Override
    public void dispose() {
        textEditorContributor.dispose();
        super.dispose();
    }
}
