// SPDX-License-Identifier: BUSL-1.1
// Copyright 2012-2026 Michael Pozhidaev <msp@luwrain.org>
// Copyright 2015-2016 Roman Volovodov <gr.rPman@gmail.com>

package org.luwrain.web;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import org.w3c.dom.Node;

import netscape.javascript.JSObject;

import javafx.scene.web.WebEngine;

import static org.luwrain.graphical.FxThread.ensure;
import static org.luwrain.util.ResourceUtils.getStringResource;

/**
 * Maps DOM nodes to their source geometry using a JavaScript injection.
 *
 * <p>This class is the Java side of the WebKit geometry collection. It
 * executes {@code injection.js} inside the given {@link WebEngine} and
 * converts the returned JavaScript structure into a map from DOM nodes to
 * {@link GeomEntry} objects.</p>
 *
 * <p>The injection script is a one-shot, synchronous scanner. It must not
 * install timers, observers, or any other asynchronous machinery. It returns
 * an object of the following shape:</p>
 *
 * <pre>
 * {
 *     dom: [
 *         { node: &lt;element&gt;, rect: &lt;ClientRect|null&gt;, text: &lt;string&gt; },
 *         ...,
 *         "__LUWRAIN_END_OF_DOM__"
 *     ]
 * }
 * </pre>
 *
 * <p>The final string value is a sentinel that terminates the Java-side
 * iteration over the {@code dom} array. Every entry before the sentinel is
 * expected to be a JavaScript object describing one element node.</p>
 *
 * <p>Instances of this class must be used from the JavaFX application
 * thread. The constructor does not execute JavaScript; scanning is deferred
 * until the first call to {@link #getEntry(Node)}.</p>
 */
public final class WebKitGeom
{
    static private final Logger log = LogManager.getLogger();

    /**
     * Name of the JavaScript resource that performs the DOM scan.
     */
    static final String INJECTION_NAME = "injection.js";

    /**
     * Final string value emitted by the injection to terminate the
     * {@code dom} array.
     */
    static private final String END_OF_DOM_SENTINEL = "__LUWRAIN_END_OF_DOM__";

    /**
     * Cached text of the injection script. It is loaded once per class
     * loader and shared by all WebKitGeom instances.
     */
    static private String injection = null;

    private final WebEngine engine;

    /**
     * Cached scan result. It is created lazily on the first call to
     * {@link #getEntry(Node)} and then reused for subsequent lookups.
     */
    private Scanner scanner = null;

    /**
     * Creates a geometry mapper for the supplied WebEngine.
     *
     * @param engine the WebEngine whose document will be scanned
     * @throws NullPointerException if {@code engine} is {@code null}
     * @throws RuntimeException if the injection resource cannot be loaded
     */
    public WebKitGeom(WebEngine engine)
    {
	if (engine == null)
	    throw new NullPointerException("engine can't be null");
	this.engine = engine;
	try {
	    if (injection == null)
	    {
		injection = getStringResource(getClass(), INJECTION_NAME);
		log.trace("The web injection loaded");
	    }
	}
	catch (IOException e)
	{
	    log.error("Unable to load the JavaScript injection", e);
	    throw new RuntimeException("Unable to load the JavaScript injection", e);
	}
    }

    /**
     * Returns the source geometry for the specified DOM node.
     *
     * <p>On the first call this method executes the injection script and
     * builds the complete node-to-geometry map. Subsequent calls reuse that
     * cached map without touching JavaScript again.</p>
     *
     * @param node the DOM node to look up
     * @return the geometry entry for {@code node}, or {@code null} when the
     *         node was not collected by the injection
     * @throws RuntimeException if the injection result is malformed
     */
    public GeomEntry getEntry(Node node)
    {
	ensure();
	if (scanner != null)
	    return scanner.nodes.get(node);

	final Object res = engine.executeScript(injection);
	if (res == null)
	    throw new RuntimeException("The result of web scanning is null");
	if (!(res instanceof JSObject))
	    throw new RuntimeException("The result of web scanning is not an instance of JSObject");

	log.trace("Performing scanning of the web page");
	scanner = new Scanner((JSObject) res);
	return scanner.nodes.get(node);
    }

    /**
     * Parses the JavaScript structure returned by the injection.
     *
     * <p>The parser reads the {@code dom} member and iterates over its slots
     * until it reaches the string sentinel. Each preceding slot must be a
     * JavaScript object with {@code node}, {@code rect}, and {@code text}
     * members.</p>
     */
    final class Scanner
    {
	final Map<Node, GeomEntry> nodes = new HashMap<>();

	/**
	 * Builds the node-to-geometry map from the injection result.
	 *
	 * @param src the JavaScript object returned by {@code injection.js}
	 * @throws RuntimeException when the structure does not match the
	 *         expected contract
	 */
	Scanner(JSObject src)
	{
	    final Object domObj = src.getMember("dom");
	    if (!(domObj instanceof JSObject))
		throw new RuntimeException("The injection result does not contain a 'dom' member");
	    final JSObject dom = (JSObject) domObj;

	    for (int i = 0; ; i++)
	    {
		final Object slot = dom.getSlot(i);
		if (slot == null)
		    throw new RuntimeException("The injection result ended before the sentinel at index " + i);
		if (slot instanceof String)
		{
		    if (!END_OF_DOM_SENTINEL.equals(slot))
			throw new RuntimeException("Unexpected sentinel value at index " + i + ": " + slot);
		    break;
		}
		if (!(slot instanceof JSObject))
		    throw new RuntimeException("Unexpected value at index " + i + ": " + slot.getClass().getName());

		readEntry((JSObject) slot);
	    }

	    log.trace("Geom scanning completed: {} nodes", nodes.size());
	}

	/**
	 * Reads a single element entry and stores it in {@link #nodes}.
	 *
	 * @param entry the JavaScript object describing one element
	 */
	private void readEntry(JSObject entry)
	{
	    final Object nodeObj = entry.getMember("node");
	    if (!(nodeObj instanceof Node))
		throw new RuntimeException("The injection entry has no DOM node: " + nodeObj);
	    final Node node = (Node) nodeObj;

	    final Object rectObj = entry.getMember("rect");
	    final JSObject rect = rectObj instanceof JSObject ? (JSObject) rectObj : null;

	    final Object textObj = entry.getMember("text");
	    final String text = textObj != null ? String.valueOf(textObj) : "";

	    int x = -1;
	    int y = -1;
	    int width = -1;
	    int height = -1;
	    if (rect != null)
	    {
		x = intValue(rect.getMember("left"));
		y = intValue(rect.getMember("top"));
		width = intValue(rect.getMember("width"));
		height = intValue(rect.getMember("height"));
	    }

	    nodes.put(node, new GeomEntry(x, y, width, height, text));
	}

	/**
	 * Converts a JavaScript number or string value to an integer.
	 *
	 * @param value the value to convert; may be {@code null}
	 * @return the integer value, or {@code 0} when {@code value} is
	 *         {@code null}
	 */
	private int intValue(Object value)
	{
	    if (value == null)
		return 0;
	    if (value instanceof Number)
		return ((Number) value).intValue();
	    return Double.valueOf(Double.parseDouble(value.toString())).intValue();
	}
    }
}

