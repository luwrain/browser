// SPDX-License-Identifier: BUSL-1.1
// Copyright 2012-2026 Michael Pozhidaev <msp@luwrain.org>
// Copyright 2015-2016 Roman Volovodov <gr.rPman@gmail.com>

/**
 * One-shot DOM geometry scanner for LUWRAIN Web Inspector.
 *
 * This script is executed explicitly by WebKitGeom from Java. It must NOT
 * install timers, observers, or any other asynchronous machinery. Its only
 * job is to synchronously walk the loaded document and return geometry for
 * every element node.
 *
 * Returned structure:
 *
 *   {
 *     dom: [
 *       { node: <element>, rect: <ClientRect|null>, text: <string> },
 *       ...,
 *       "__LUWRAIN_END_OF_DOM__"
 *     ]
 *   }
 *
 * The Java side (WebKitGeom.Scanner) reads the "dom" member and iterates
 * slots until it encounters a String value. That sentinel must therefore
 * always be the final element of the array.
 */
(function () {
    'use strict';

    var END_OF_DOM_SENTINEL = '__LUWRAIN_END_OF_DOM__';

    /**
     * Computes the bounding rectangle for an element node.
     *
     * getBoundingClientRect() is available for normal elements in the
     * supported WebEngine. The range-based fallback is kept for unusual
     * cases where an engine does not expose the method on a particular
     * element.
     */
    function getRect(element) {
        if (typeof element.getBoundingClientRect === 'function') {
            return element.getBoundingClientRect();
        }

        if (typeof document.createRange === 'function') {
            try {
                var range = document.createRange();
                range.selectNodeContents(element);
                return range.getBoundingClientRect();
            } catch (e) {
                return null;
            }
        }

        return null;
    }

    /**
     * Returns the text content of an element or an empty string when the
     * content is unavailable.
     */
    function getText(element) {
        try {
            return element.textContent !== null && element.textContent !== undefined
                ? element.textContent
                : '';
        } catch (e) {
            return '';
        }
    }

    /**
     * Recursively collects geometry entries for the given element and all of
     * its element descendants.
     *
     * Non-element nodes are skipped on purpose: geometry collection is only
     * meaningful for elements. Text content of an element is still available
     * through the "text" member of the corresponding entry.
     */
    function collectElement(element, result) {
        result.push({
            node: element,
            rect: getRect(element),
            text: getText(element)
        });

        var child = element.firstChild;
        while (child !== null) {
            if (child.nodeType === 1) {
                collectElement(child, result);
            }
            child = child.nextSibling;
        }
    }

    var entries = [];

    if (document.documentElement !== null) {
        collectElement(document.documentElement, entries);
    }

    // The sentinel terminates the Java-side slot iteration.
    entries.push(END_OF_DOM_SENTINEL);

    return {
        dom: entries
    };
})();

