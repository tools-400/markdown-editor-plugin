/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.preview;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

import org.eclipse.swt.widgets.Display;

/**
 * Finds the hidden window of the Internet Explorer of the thread of the user
 * interface of this process and discards its pending paint. It calls Windows
 * with the internal classes of SWT. Their methods differ between the versions
 * of SWT of RDi 9.6, 9.8 and 9.9, therefore they are called by reflection.
 * <p>
 * The calls only read the windows of other programs and send no message to
 * them. A window is only changed, if it belongs to this process and to the
 * thread of the user interface.
 */
public class Win32Windows implements IeHangDetector.Windows {

    /** Class of the hidden window of the Internet Explorer. */
    public static final String HIDDEN_WINDOW_CLASS = "Internet Explorer_Hidden"; //$NON-NLS-1$

    private static final String PACKAGE = "org.eclipse.swt.internal.win32."; //$NON-NLS-1$

    private static final int GW_HWNDNEXT = 2;
    private static final int GW_CHILD = 5;
    private static final int RDW_VALIDATE = 0x0008;
    private static final int RDW_NOINTERNALPAINT = 0x0020;

    private static final int MAX_CLASS_NAME = 256;

    /** Ends the search, if the list of windows changes while it is read. */
    private static final int MAX_WINDOWS = 100000;

    private final int processId;
    private final int threadId;
    private final Method getDesktopWindow;
    private final Method getWindow;
    private final Method getWindowThreadProcessId;
    private final Method getClassName;
    private final Method getUpdateRect;
    private final Method redrawWindow;
    private final Constructor<?> rect;
    /** Only SWT of RDi 9.6: the class name is returned in a TCHAR. */
    private final Constructor<?> tchar;
    private final Method tcharToString;

    private Win32Windows(Class<?> anOs, Class<?> aRect, Class<?> aTchar) throws ReflectiveOperationException {

        getDesktopWindow = anOs.getMethod("GetDesktopWindow"); //$NON-NLS-1$
        getWindow = anOs.getMethod("GetWindow", long.class, int.class); //$NON-NLS-1$
        getWindowThreadProcessId = anOs.getMethod("GetWindowThreadProcessId", long.class, int[].class); //$NON-NLS-1$
        getUpdateRect = anOs.getMethod("GetUpdateRect", long.class, aRect, boolean.class); //$NON-NLS-1$
        redrawWindow = anOs.getMethod("RedrawWindow", long.class, aRect, long.class, int.class); //$NON-NLS-1$
        rect = aRect.getConstructor();

        Method classNameInChars = findMethod(anOs, "GetClassName", long.class, char[].class, int.class); //$NON-NLS-1$
        if (classNameInChars != null) {
            getClassName = classNameInChars;
            tchar = null;
            tcharToString = null;
        } else {
            getClassName = anOs.getMethod("GetClassName", long.class, aTchar, int.class); //$NON-NLS-1$
            tchar = aTchar.getConstructor(int.class, int.class);
            tcharToString = aTchar.getMethod("toString", int.class, int.class); //$NON-NLS-1$
        }

        processId = (Integer)anOs.getMethod("GetCurrentProcessId").invoke(null); //$NON-NLS-1$
        threadId = (Integer)anOs.getMethod("GetCurrentThreadId").invoke(null); //$NON-NLS-1$
    }

    /**
     * Creates the access to the windows. Must be called in the thread of the
     * user interface.
     *
     * @return the access
     * @throws ReflectiveOperationException if this is not Windows or SWT lacks
     *         a method
     */
    public static Win32Windows create() throws ReflectiveOperationException {
        ClassLoader loader = Display.class.getClassLoader();
        Class<?> tcharClass = findClass(PACKAGE + "TCHAR", loader); //$NON-NLS-1$
        return new Win32Windows(Class.forName(PACKAGE + "OS", true, loader), Class.forName(PACKAGE + "RECT", true, loader), tcharClass); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Override
    public long findHiddenWindow() {
        long window = callLong(getWindow, callLong(getDesktopWindow), GW_CHILD);
        for (int i = 0; window != 0 && i < MAX_WINDOWS; i++) {
            if (isHiddenWindow(window)) {
                return window;
            }
            window = callLong(getWindow, window, GW_HWNDNEXT);
        }
        return 0;
    }

    @Override
    public boolean isHiddenWindow(long aWindow) {
        int[] windowProcessId = new int[1];
        int windowThreadId = (Integer)call(getWindowThreadProcessId, aWindow, windowProcessId);
        return windowThreadId == threadId && windowProcessId[0] == processId && HIDDEN_WINDOW_CLASS.equals(getClassName(aWindow));
    }

    @Override
    public boolean hasPendingPaint(long aWindow) {
        return (Boolean)call(getUpdateRect, aWindow, newInstance(rect), false);
    }

    @Override
    public boolean discardPendingPaint(long aWindow) {
        return (Boolean)call(redrawWindow, aWindow, null, 0L, RDW_VALIDATE | RDW_NOINTERNALPAINT);
    }

    private String getClassName(long aWindow) {
        if (tchar == null) {
            char[] name = new char[MAX_CLASS_NAME];
            int length = (Integer)call(getClassName, aWindow, name, name.length);
            return new String(name, 0, Math.max(0, length));
        }
        Object name = newInstance(tchar, 0, MAX_CLASS_NAME);
        int length = (Integer)call(getClassName, aWindow, name, MAX_CLASS_NAME);
        try {
            return (String)tcharToString.invoke(name, 0, Math.max(0, length));
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException(e);
        }
    }

    private static long callLong(Method aMethod, Object... someArguments) {
        return (Long)call(aMethod, someArguments);
    }

    private static Object call(Method aMethod, Object... someArguments) {
        try {
            return aMethod.invoke(null, someArguments);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object newInstance(Constructor<?> aConstructor, Object... someArguments) {
        try {
            return aConstructor.newInstance(someArguments);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Method findMethod(Class<?> aClass, String aName, Class<?>... someParameterTypes) {
        try {
            return aClass.getMethod(aName, someParameterTypes);
        } catch (NoSuchMethodException e) {
            return null;
        }
    }

    private static Class<?> findClass(String aName, ClassLoader aLoader) {
        try {
            return Class.forName(aName, true, aLoader);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }
}
