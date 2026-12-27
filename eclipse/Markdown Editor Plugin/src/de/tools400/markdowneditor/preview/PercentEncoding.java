/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.preview;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

/**
 * Converts the path of a URL to plain text and back.
 */
final class PercentEncoding {

    private static final String UNRESERVED_CHARACTERS = "/-._~!$&'()*+,;=:@"; //$NON-NLS-1$
    private static final Charset WINDOWS_CHARSET = Charset.forName("windows-1252"); //$NON-NLS-1$

    private PercentEncoding() {
    }

    /**
     * Returns the plain text of a path. A percent sign without two hexadecimal
     * digits is kept.
     *
     * @param aPath - path, whose special characters can be encoded
     */
    static String decode(String aPath) {

        if (aPath.indexOf('%') < 0) {
            return aPath;
        }

        StringBuilder decoded = new StringBuilder(aPath.length());
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        for (int i = 0; i < aPath.length();) {
            int value = aPath.charAt(i) == '%' ? getEncodedByte(aPath, i) : -1;
            if (value >= 0) {
                bytes.write(value);
                i += 3;
            } else {
                // Several bytes can belong to one character
                if (bytes.size() > 0) {
                    decoded.append(toText(bytes));
                }
                decoded.append(aPath.charAt(i));
                i++;
            }
        }

        return decoded.append(toText(bytes)).toString();
    }

    /** Returns the text of encoded bytes and removes them. */
    private static String toText(ByteArrayOutputStream someBytes) {

        byte[] bytes = someBytes.toByteArray();
        someBytes.reset();
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            // Old programs encode the characters of Windows
            return new String(bytes, WINDOWS_CHARSET);
        }
    }

    /**
     * Encodes the special characters of a path.
     *
     * @param aPath - plain text
     * @param anIsAscii - <code>true</code> to encode all characters, that are
     *        not ASCII, <code>false</code> to keep them
     */
    static String encode(String aPath, boolean anIsAscii) {

        StringBuilder encoded = new StringBuilder(aPath.length() + 16);
        for (int i = 0; i < aPath.length();) {
            int character = aPath.codePointAt(i);
            i += Character.charCount(character);
            boolean isPlain = character > 127 ? !anIsAscii : isAlphanumeric(character) || UNRESERVED_CHARACTERS.indexOf(character) >= 0;
            if (isPlain) {
                encoded.appendCodePoint(character);
            } else {
                for (byte value : new String(Character.toChars(character)).getBytes(StandardCharsets.UTF_8)) {
                    encoded.append(String.format("%%%02X", value & 0xFF)); //$NON-NLS-1$
                }
            }
        }

        return encoded.toString();
    }

    private static int getEncodedByte(String aPath, int anOffset) {
        if (anOffset + 2 >= aPath.length()) {
            return -1;
        }
        int high = Character.digit(aPath.charAt(anOffset + 1), 16);
        int low = Character.digit(aPath.charAt(anOffset + 2), 16);
        return high < 0 || low < 0 ? -1 : high * 16 + low;
    }

    private static boolean isAlphanumeric(int aCharacter) {
        return (aCharacter >= 'a' && aCharacter <= 'z') || (aCharacter >= 'A' && aCharacter <= 'Z') || (aCharacter >= '0' && aCharacter <= '9');
    }
}
