/*******************************************************************************
 * Copyright (c) 2026 Thomas Raddatz
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Common Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/cpl-v10.html
 *******************************************************************************/

package de.tools400.markdowneditor.preview;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Checks the URLs of a document and makes the relative ones absolute.
 * <p>
 * All URLs are plain text without HTML entities. The path of a relative URL is
 * decoded, before it is appended to the folder of the document, and encoded
 * afterwards as the browser needs it. It never leaves the drive or the share of
 * the document: a document must not connect to other servers.
 */
public class UrlResolver {

    private static final List<String> SAFE_SCHEMES = Arrays.asList("http:", "https:", "mailto:"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    private static final String SHARE = "//"; //$NON-NLS-1$
    private static final String IMAGE_DATA = "data:image/"; //$NON-NLS-1$

    /**
     * Drive or share of the document, e.g. <code>/C:</code> or
     * <code>//server/share</code>, or <code>null</code>, if it is not a file.
     */
    private String root;
    private List<String> folders = Collections.emptyList();

    /**
     * @param aBaseUri - URI of the document, or <code>null</code>, if it has
     *        none
     */
    public UrlResolver(URI aBaseUri) {
        if (aBaseUri != null && "file".equalsIgnoreCase(aBaseUri.getScheme()) && aBaseUri.getPath() != null) { //$NON-NLS-1$
            setDocument(aBaseUri.getAuthority() == null ? aBaseUri.getPath() : "//" + aBaseUri.getAuthority() + aBaseUri.getPath()); //$NON-NLS-1$
        }
    }

    /**
     * Returns the URL for a link. The browser returns it, when the user clicks
     * the link. The Internet Explorer changes characters, that are not ASCII,
     * on the way, therefore they are encoded. The anchor of a link to another
     * file is not used and left out.
     *
     * @param aUrl - URL of the document
     * @return the URL, or <code>null</code>, if it is empty or not allowed
     */
    public String resolveLink(String aUrl) {
        return resolve(aUrl, false);
    }

    /**
     * Returns the URL for an image. The Internet Explorer does not find a file,
     * if characters of its path, that are not ASCII, are encoded.
     *
     * @param aUrl - URL of the document
     * @return the URL, or <code>null</code>, if it is empty or not allowed
     */
    public String resolveImage(String aUrl) {
        return resolve(aUrl, true);
    }

    /**
     * Returns the path of the file, that belongs to the location, which the
     * browser returns for a link.
     *
     * @param aLocation - location of the browser
     * @return path of the file, or <code>null</code>, if it is not a file
     */
    public static String getFilePath(String aLocation) {

        if (aLocation.startsWith("\\\\")) { //$NON-NLS-1$
            // A file on a share: the path is plain text
            return aLocation;
        }

        if (!aLocation.startsWith("file:")) { //$NON-NLS-1$
            return null;
        }

        String path = PercentEncoding.decode(aLocation.substring("file:".length()).split("[?#]", 2)[0]); //$NON-NLS-1$ //$NON-NLS-2$
        return path.replaceFirst("^///", "/"); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private String resolve(String aUrl, boolean anIsImage) {

        String url = aUrl.trim();
        String scheme = getScheme(url);
        if (url.isEmpty() || hasControlCharacter(url)) {
            return null;
        }

        if (scheme != null) {
            boolean isImageData = anIsImage && url.toLowerCase(Locale.ENGLISH).startsWith(IMAGE_DATA);
            return SAFE_SCHEMES.contains(scheme) || isImageData ? url : null;
        }

        if (url.startsWith("#")) { //$NON-NLS-1$
            return url;
        }

        url = url.replace('\\', '/');
        if (url.startsWith("//")) { //$NON-NLS-1$
            // A server without scheme, never a share
            return "https:" + url; //$NON-NLS-1$
        }

        if (root == null) {
            // A document without a file, e.g. a revision of the history of
            // Git: Edge would resolve a relative link against the page of the
            // preview and open another file
            return anIsImage ? url : null;
        }

        String path = PercentEncoding.decode(url.split("[?#]", 2)[0]); //$NON-NLS-1$
        if (hasControlCharacter(path)) {
            return null;
        }
        String file = getFile(path.replace('\\', '/'));

        if (file.startsWith(SHARE)) {
            // For a share the browser returns the plain path of a link
            return "file:" + PercentEncoding.encode(file, false); //$NON-NLS-1$
        }

        return "file://" + PercentEncoding.encode(file, !anIsImage); //$NON-NLS-1$
    }

    private void setDocument(String aPath) {

        List<String> segments = new ArrayList<>();
        for (String segment : aPath.split("/")) { //$NON-NLS-1$
            if (!segment.isEmpty()) {
                segments.add(segment);
            }
        }

        int rootLength;
        if (aPath.startsWith("//") && segments.size() > 2) { //$NON-NLS-1$
            rootLength = 2;
            root = "//" + segments.get(0) + "/" + segments.get(1); //$NON-NLS-1$ //$NON-NLS-2$
        } else if (!segments.isEmpty() && segments.get(0).matches("[A-Za-z]:")) { //$NON-NLS-1$
            rootLength = 1;
            root = "/" + segments.get(0); //$NON-NLS-1$
        } else {
            rootLength = 0;
            root = ""; //$NON-NLS-1$
        }
        folders = segments.subList(rootLength, Math.max(rootLength, segments.size() - 1));
    }

    /**
     * Returns the absolute path of a file, starting with the root of the
     * document, whatever the path contains.
     */
    private String getFile(String aPath) {

        List<String> segments = new ArrayList<>();
        if (!aPath.startsWith("/")) { //$NON-NLS-1$
            segments.addAll(folders);
        }
        for (String segment : aPath.split("/")) { //$NON-NLS-1$
            if ("..".equals(segment)) { //$NON-NLS-1$
                if (!segments.isEmpty()) {
                    segments.remove(segments.size() - 1);
                }
            } else if (!segment.isEmpty() && !".".equals(segment)) { //$NON-NLS-1$
                segments.add(segment);
            }
        }

        return root + "/" + String.join("/", segments); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /**
     * Returns the part of a URL up to the first colon, in lower case, or
     * <code>null</code>, if the URL is relative.
     */
    private String getScheme(String aUrl) {
        for (int i = 0; i < aUrl.length(); i++) {
            char character = aUrl.charAt(i);
            if (character == ':') {
                return aUrl.substring(0, i + 1).toLowerCase(Locale.ENGLISH);
            }
            if (character == '/' || character == '\\' || character == '?' || character == '#') {
                return null;
            }
        }
        return null;
    }

    private boolean hasControlCharacter(String aText) {
        for (int i = 0; i < aText.length(); i++) {
            if (Character.isISOControl(aText.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}
