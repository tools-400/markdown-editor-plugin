/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.editor;

import org.eclipse.jface.preference.IPreferenceStore;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.SashForm;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.swt.widgets.ToolItem;

import de.tools400.markdowneditor.MarkdownEditorPlugin;
import de.tools400.markdowneditor.Messages;

/**
 * Displays the source and the preview, both together or one of them. The
 * arrangement and the position of the sash are stored for the workspace.
 */
class SplitPane {

    /** Arrangement of the source and the preview. */
    enum Arrangement {
        /** Depends on the width of the editor. */
        AUTOMATIC,
        SIDE_BY_SIDE,
        STACKED
    }

    static final String PREFERENCE_ARRANGEMENT = "split.arrangement"; //$NON-NLS-1$
    static final String PREFERENCE_RATIO = "split.ratio"; //$NON-NLS-1$

    /** Automatic: width of the editor for both halves side by side. */
    private static final int MIN_CHARACTERS_SIDE_BY_SIDE = 140;

    private static final int TOTAL_WEIGHT = 1000;
    private static final int MIN_WEIGHT = 50;

    private final IPreferenceStore preferenceStore;
    private final SashForm sashForm;

    private Control source;
    private Control preview;
    private Control text;
    private Arrangement arrangement;
    private int storedRatio;
    private ToolItem button;

    SplitPane(CTabFolder aFolder, IPreferenceStore aPreferenceStore) {
        preferenceStore = aPreferenceStore;
        sashForm = new SashForm(aFolder, SWT.HORIZONTAL | SWT.SMOOTH);
        arrangement = readArrangement();
        createButton(aFolder);
    }

    SashForm getControl() {
        return sashForm;
    }

    /**
     * Sets the controls, which must be children of the split pane.
     *
     * @param aSource - left or upper half
     * @param aPreview - right or lower half
     * @param aText - text field of the source, whose font is used for the width
     */
    void setControls(Control aSource, Control aPreview, Control aText) {

        source = aSource;
        preview = aPreview;
        text = aText;

        int ratio = preferenceStore.getInt(PREFERENCE_RATIO);
        storedRatio = ratio < MIN_WEIGHT || ratio > TOTAL_WEIGHT - MIN_WEIGHT ? TOTAL_WEIGHT / 2 : ratio;
        sashForm.setWeights(new int[] { storedRatio, TOTAL_WEIGHT - storedRatio });

        sashForm.addListener(SWT.Resize, event -> updateOrientation());
        sashForm.addListener(SWT.Dispose, event -> storeRatio());
    }

    /**
     * Displays one or both controls.
     */
    void show(boolean anIsSourceVisible, boolean anIsPreviewVisible) {
        boolean isSplit = anIsSourceVisible && anIsPreviewVisible;
        button.setEnabled(isSplit);
        updateOrientation();
        // The sash form only makes the other control very small: it could still
        // get the focus and the keys
        source.setVisible(anIsSourceVisible);
        preview.setVisible(anIsPreviewVisible);
        if (isSplit) {
            sashForm.setMaximizedControl(null);
        } else {
            sashForm.setMaximizedControl(anIsSourceVisible ? source : preview);
        }
    }

    private void setArrangement(Arrangement anArrangement) {
        arrangement = anArrangement;
        preferenceStore.setValue(PREFERENCE_ARRANGEMENT, anArrangement.name());
        updateOrientation();
    }

    private void updateOrientation() {
        boolean isSideBySide = arrangement == Arrangement.SIDE_BY_SIDE || (arrangement == Arrangement.AUTOMATIC && isWide());
        int orientation = isSideBySide ? SWT.HORIZONTAL : SWT.VERTICAL;
        if (sashForm.getOrientation() != orientation) {
            sashForm.setOrientation(orientation);
        }
    }

    private boolean isWide() {
        int width = sashForm.getClientArea().width;
        if (width == 0) {
            // The editor has no size yet
            return sashForm.getOrientation() == SWT.HORIZONTAL;
        }
        GC gc = new GC(text);
        try {
            return width >= MIN_CHARACTERS_SIDE_BY_SIDE * gc.textExtent("0").x; //$NON-NLS-1$
        } finally {
            gc.dispose();
        }
    }

    private Arrangement readArrangement() {
        String name = preferenceStore.getString(PREFERENCE_ARRANGEMENT);
        for (Arrangement value : Arrangement.values()) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        return Arrangement.AUTOMATIC;
    }

    /** Another editor could have stored a ratio, if this one did not change. */
    private void storeRatio() {
        int[] weights = sashForm.getWeights();
        int ratio = Math.round(weights[0] * (float)TOTAL_WEIGHT / (weights[0] + weights[1]));
        if (Math.abs(ratio - storedRatio) > 1) {
            preferenceStore.setValue(PREFERENCE_RATIO, ratio);
        }
    }

    /** Creates the button with the menu of the arrangements beside the tabs. */
    private void createButton(CTabFolder aFolder) {

        ToolBar toolBar = new ToolBar(aFolder, SWT.FLAT);
        button = new ToolItem(toolBar, SWT.PUSH);
        button.setImage(MarkdownEditorPlugin.getDefault().getImageRegistry().get(MarkdownEditorPlugin.IMAGE_ARRANGEMENT));
        button.setToolTipText(Messages.Tooltip_Arrangement);

        // The menu belongs to the window, not to the tool bar
        Menu menu = new Menu(toolBar);
        toolBar.addListener(SWT.Dispose, event -> menu.dispose());
        createMenuItem(menu, Arrangement.AUTOMATIC, Messages.Label_Arrangement_automatic);
        createMenuItem(menu, Arrangement.SIDE_BY_SIDE, Messages.Label_Arrangement_side_by_side);
        createMenuItem(menu, Arrangement.STACKED, Messages.Label_Arrangement_stacked);
        button.addListener(SWT.Selection, event -> {
            Rectangle bounds = button.getBounds();
            menu.setLocation(toolBar.toDisplay(bounds.x, bounds.y + bounds.height));
            menu.setVisible(true);
        });

        aFolder.setTabHeight(Math.max(aFolder.getTabHeight(), toolBar.computeSize(SWT.DEFAULT, SWT.DEFAULT).y));
        aFolder.setTopRight(toolBar);
    }

    private void createMenuItem(Menu aMenu, Arrangement anArrangement, String aText) {
        MenuItem item = new MenuItem(aMenu, SWT.RADIO);
        item.setText(aText);
        item.setSelection(arrangement == anArrangement);
        item.addListener(SWT.Selection, event -> {
            if (item.getSelection()) {
                setArrangement(anArrangement);
            }
        });
    }
}
