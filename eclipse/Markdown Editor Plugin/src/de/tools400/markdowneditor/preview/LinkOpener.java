/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.preview;

import java.io.File;
import java.net.URL;

import org.eclipse.core.filesystem.EFS;
import org.eclipse.core.filesystem.IFileStore;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.program.Program;
import org.eclipse.ui.IEditorDescriptor;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;

import de.tools400.markdowneditor.MarkdownEditorPlugin;
import de.tools400.markdowneditor.Messages;

/**
 * Opens the links of the preview: web pages in the browser of the system, files
 * in their editor.
 */
public class LinkOpener {

    private final IWorkbenchPage page;

    public LinkOpener(IWorkbenchPage aPage) {
        page = aPage;
    }

    /**
     * Opens a link.
     *
     * @param aUrl - absolute URL
     */
    public void open(String aUrl) {

        try {
            String path = UrlResolver.getFilePath(aUrl);
            if (path != null) {
                openFile(path);
            } else if (aUrl.startsWith("mailto:")) { //$NON-NLS-1$
                Program.launch(aUrl);
            } else if (aUrl.startsWith("http:") || aUrl.startsWith("https:")) { //$NON-NLS-1$ //$NON-NLS-2$
                PlatformUI.getWorkbench().getBrowserSupport().getExternalBrowser().openURL(new URL(aUrl));
            }
        } catch (Exception e) {
            MarkdownEditorPlugin.getDefault().logError("Could not open the link: " + aUrl, e); //$NON-NLS-1$
            showError(NLS.bind(Messages.Error_Cannot_open_A, aUrl));
        }
    }

    private void openFile(String aPath) throws Exception {

        IFileStore store = EFS.getLocalFileSystem().fromLocalFile(new File(aPath));
        if (!store.fetchInfo().exists() || store.fetchInfo().isDirectory()) {
            showError(NLS.bind(Messages.Error_File_not_found_A, store.toString()));
            return;
        }

        // A document must not start a program without the user knowing it
        if (isOpenedExternally(store.getName()) && !MessageDialog.openQuestion(page.getWorkbenchWindow().getShell(), Messages.Title_Markdown_Editor,
            NLS.bind(Messages.Question_Open_external_A, store.toString()))) {
            return;
        }

        for (IFile file : ResourcesPlugin.getWorkspace().getRoot().findFilesForLocationURI(store.toURI())) {
            if (file.isAccessible()) {
                IDE.openEditor(page, file);
                return;
            }
        }
        IDE.openEditorOnFileStore(page, store);
    }

    private boolean isOpenedExternally(String aFileName) {
        try {
            IEditorDescriptor editor = IDE.getEditorDescriptor(aFileName, true, false);
            return !editor.isInternal();
        } catch (PartInitException e) {
            return true;
        }
    }

    private void showError(String aMessage) {
        MessageDialog.openError(page.getWorkbenchWindow().getShell(), Messages.Title_Markdown_Editor, aMessage);
    }
}
