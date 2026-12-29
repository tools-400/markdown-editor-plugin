/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor;

import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.jface.resource.ImageRegistry;
import org.eclipse.ui.plugin.AbstractUIPlugin;
import org.osgi.framework.BundleContext;

/**
 * The activator class controls the plug-in life cycle.
 */
public class MarkdownEditorPlugin extends AbstractUIPlugin {

    /** The plug-in ID */
    public static final String PLUGIN_ID = "de.tools400.markdowneditor.plugin"; //$NON-NLS-1$

    /** Key of the image for the arrangement of source and preview */
    public static final String IMAGE_ARRANGEMENT = "arrangement"; //$NON-NLS-1$

    /** The shared instance */
    private static MarkdownEditorPlugin plugin;

    @Override
    public void start(BundleContext aContext) throws Exception {
        super.start(aContext);
        plugin = this;
    }

    @Override
    public void stop(BundleContext aContext) throws Exception {
        plugin = null;
        super.stop(aContext);
    }

    @Override
    protected void initializeImageRegistry(ImageRegistry aRegistry) {
        aRegistry.put(IMAGE_ARRANGEMENT, imageDescriptorFromPlugin(PLUGIN_ID, "icons/arrangement.png")); //$NON-NLS-1$
    }

    /**
     * Returns the shared instance.
     *
     * @return the shared instance
     */
    public static MarkdownEditorPlugin getDefault() {
        return plugin;
    }

    /**
     * Writes an error to the error log.
     *
     * @param aMessage - English message
     * @param anException - the exception
     */
    public void logError(String aMessage, Throwable anException) {
        getLog().log(new Status(IStatus.ERROR, PLUGIN_ID, aMessage, anException));
    }

    /**
     * Writes a warning to the error log.
     *
     * @param aMessage - English message
     * @param anException - the exception, or <code>null</code>
     */
    public void logWarning(String aMessage, Throwable anException) {
        getLog().log(new Status(IStatus.WARNING, PLUGIN_ID, aMessage, anException));
    }
}
