/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor;

import org.eclipse.osgi.util.NLS;

public class Messages extends NLS {
    private static final String BUNDLE_NAME = "de.tools400.markdowneditor.messages"; //$NON-NLS-1$

    public static String Label_Source;
    public static String Label_Split;
    public static String Label_Preview;

    public static String Tooltip_Arrangement;
    public static String Label_Arrangement_automatic;
    public static String Label_Arrangement_side_by_side;
    public static String Label_Arrangement_stacked;

    public static String Title_Markdown_Editor;
    public static String Question_Open_external_A;
    public static String Error_File_not_found_A;
    public static String Error_Cannot_open_A;
    public static String Error_No_browser_A;
    public static String Error_Nested_too_deeply;

    static {
        // initialize resource bundle
        NLS.initializeMessages(BUNDLE_NAME, Messages.class);
    }

    private Messages() {
    }
}
