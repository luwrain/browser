// SPDX-License-Identifier: BUSL-1.1
// Copyright 2012-2026 Michael Pozhidaev <msp@luwrain.org>

package org.luwrain.web;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import javafx.application.Platform;
import javafx.concurrent.Worker;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;

import netscape.javascript.JSObject;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Test that verifies a WebEngine can load a page by URL without accessing
 * the internet.
 *
 * <p>The page is served by a small in-process mock HTTP server running on
 * the loopback interface. This keeps the test deterministic and offline.</p>
 */
public class WebViewTest extends JavaFxTestBase
{
    @Test
    public void loadsMockPageByUrl()
    {
        final var html = "<html><head><title>Mock Page</title></head><body><h1>Hello</h1></body></html>";

        try (final var server = new MockHttpServer(html))
        {
            final var engineRef = new AtomicReference<WebEngine>();
            final var stateRef = new AtomicReference<Worker.State>();
            final var failureRef = new AtomicReference<Throwable>();
            final var latch = new CountDownLatch(1);

            Platform.runLater(() ->
            {
                try
                {
                    final var view = new WebView();
                    final var engine = view.getEngine();
                    engineRef.set(engine);

                    engine.getLoadWorker().stateProperty().addListener((observableValue, oldState, newState) ->
                    {
                        if (newState == Worker.State.SUCCEEDED)
                        {
                            stateRef.set(newState);
                            latch.countDown();
                        }
                        else if (newState == Worker.State.FAILED)
                        {
                            stateRef.set(newState);
                            failureRef.set(engine.getLoadWorker().getException());
                            latch.countDown();
                        }
                    });

                    engine.load(server.getUrl());
                }
                catch (Throwable e)
                {
                    failureRef.set(e);
                    latch.countDown();
                }
            });

            try {
                assertTrue(latch.await(15, TimeUnit.SECONDS),
                           "The JavaFX application thread did not finish loading the page in time");
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                fail("Interrupted while waiting for the page load", e);
            }

            assertNull(failureRef.get(), "The page load must not fail");
            assertNotNull(engineRef.get(), "The WebEngine must be created on the JavaFX application thread");
            assertEquals(Worker.State.SUCCEEDED, stateRef.get(), "The page must load successfully from the mock server");
            assertTrue(server.wasPageRequested(), "The mock server must receive the page request");
        }
        catch (IOException e)
        {
            fail("Unable to start the mock HTTP server", e);
        }
    }

    @Test
    public void loadsInjectionIntoWebEngine()
    {
        final String injection;
        try
        {
            injection = readInjectionResource();
        }
        catch (IOException e)
        {
            fail("Unable to read injection.js from the classpath", e);
            return;
        }

        final var html = "<html><head><title>Injection Test</title></head><body><h1>Hello</h1></body></html>";

        try (final var server = new MockHttpServer(html))
        {
            final var engineRef = new AtomicReference<WebEngine>();
            final var resultRef = new AtomicReference<Object>();
            final var domIsJsObjectRef = new AtomicBoolean(false);
            final var sentinelFoundRef = new AtomicBoolean(false);
            final var entryCountRef = new AtomicInteger(0);
            final var failureRef = new AtomicReference<Throwable>();
            final var latch = new CountDownLatch(1);

            Platform.runLater(() ->
            {
                try
                {
                    final var view = new WebView();
                    final var engine = view.getEngine();
                    engineRef.set(engine);

                    engine.getLoadWorker().stateProperty().addListener((observableValue, oldState, newState) ->
                    {
                        if (newState == Worker.State.SUCCEEDED)
                        {
                            try
                            {
                                final Object result = engine.executeScript(injection);
                                resultRef.set(result);

                                if (result instanceof JSObject)
                                {
                                    final JSObject jsResult = (JSObject) result;
                                    final Object domMember = jsResult.getMember("dom");
                                    domIsJsObjectRef.set(domMember instanceof JSObject);

                                    if (domMember instanceof JSObject)
                                    {
                                        final JSObject dom = (JSObject) domMember;
                                        int index = 0;
                                        int entryCount = 0;
                                        boolean sentinelFound = false;

                                        while (true)
                                        {
                                            final Object slot = dom.getSlot(index);
                                            if (slot == null)
                                                break;

                                            if (slot instanceof String)
                                            {
                                                sentinelFound = true;
                                                break;
                                            }

                                            if (slot instanceof JSObject)
                                                entryCount++;

                                            index++;
                                        }

                                        sentinelFoundRef.set(sentinelFound);
                                        entryCountRef.set(entryCount);
                                    }
                                }
                            }
                            catch (Throwable e)
                            {
                                failureRef.set(e);
                            }
                            finally
                            {
                                latch.countDown();
                            }
                        }
                        else if (newState == Worker.State.FAILED)
                        {
                            failureRef.set(engine.getLoadWorker().getException());
                            latch.countDown();
                        }
                    });

                    engine.load(server.getUrl());
                }
                catch (Throwable e)
                {
                    failureRef.set(e);
                    latch.countDown();
                }
            });

            try
            {
                assertTrue(latch.await(15, TimeUnit.SECONDS),
                           "The JavaFX application thread did not load and inject the script in time");
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                fail("Interrupted while waiting for the injection test", e);
            }

            assertNull(failureRef.get(), "The injection execution must not fail");
            assertNotNull(engineRef.get(), "The WebEngine must be created on the JavaFX application thread");

            final Object result = resultRef.get();
            assertNotNull(result, "The injection must return a non-null result");
            assertTrue(result instanceof JSObject, "The injection must return a JavaScript object");

            assertTrue(domIsJsObjectRef.get(), "The injection result must contain a 'dom' member that is a JavaScript object");
            assertTrue(sentinelFoundRef.get(), "The 'dom' array must end with a string sentinel");
            assertTrue(entryCountRef.get() > 0, "The 'dom' array must contain at least one element geometry entry");
        }
        catch (IOException e)
        {
            fail("Unable to start the mock HTTP server", e);
        }
    }

    private static String readInjectionResource() throws IOException
    {
        try (final var in = WebViewTest.class.getResourceAsStream("/org/luwrain/web/injection.js"))
        {
            if (in == null)
                throw new IOException("Unable to find /org/luwrain/web/injection.js on the classpath");

            final var result = new StringBuilder();
            try (final var reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)))
            {
                String line;
                while ((line = reader.readLine()) != null)
                    result.append(line).append('\n');
            }
            return result.toString();
        }
    }

    /**
     * Minimal single-purpose HTTP server used as an offline page mock.
     *
     * <p>It listens on an ephemeral loopback port and answers every request
     * with the same HTML document. It is intentionally not a full HTTP
     * server implementation; it is just enough for a WebEngine load.</p>
     */
    static final class MockHttpServer implements AutoCloseable
    {
        private final String html;
        private final ServerSocket serverSocket;
        private final Thread thread;
        private final int port;
        private final AtomicBoolean pageRequested = new AtomicBoolean(false);

        MockHttpServer(String html) throws IOException
        {
            this.html = html;
            this.serverSocket = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
            this.port = serverSocket.getLocalPort();
            this.thread = new Thread(this::serve, "mock-http-server");
            this.thread.setDaemon(true);
            this.thread.start();
        }

        String getUrl()
        {
            return "http://127.0.0.1:" + port + "/page";
        }

        boolean wasPageRequested()
        {
            return pageRequested.get();
        }

        @Override
        public void close() throws IOException
        {
            serverSocket.close();
        }

        private void serve()
        {
            while (!serverSocket.isClosed())
            {
                try (final var socket = serverSocket.accept())
                {
                    handle(socket);
                }
                catch (IOException e)
                {
                    // The server socket was closed; the test is finishing.
                    break;
                }
            }
        }

        private void handle(Socket socket) throws IOException
        {
            final var reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            String line;
            String requestLine = null;
            while ((line = reader.readLine()) != null && !line.isEmpty())
            {
                if (requestLine == null)
                    requestLine = line;
            }

            if (requestLine != null && requestLine.contains(" /page "))
                pageRequested.set(true);

            final byte[] body = html.getBytes(StandardCharsets.UTF_8);
            final String header = "HTTP/1.1 200 OK\r\n"
                + "Content-Type: text/html; charset=UTF-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n"
                + "\r\n";

            final var output = socket.getOutputStream();
            output.write(header.getBytes(StandardCharsets.US_ASCII));
            output.write(body);
            output.flush();
        }
    }
}

