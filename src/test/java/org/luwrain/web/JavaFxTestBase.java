// SPDX-License-Identifier: BUSL-1.1
// Copyright 2012-2026 Michael Pozhidaev <msp@luwrain.org>

package org.luwrain.web;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;

import javafx.application.Platform;

/**
 * Shared base class for tests that require a running JavaFX platform.
 *
 * <p>JavaFX can be started only once per JVM. After {@link Platform#exit()}
 * has been called, the platform cannot be restarted in the same JVM. This
 * base class therefore starts the platform lazily and guards the startup so
 * that any number of test classes can share one platform instance.</p>
 *
 * <p>The {@code @AfterAll} hook is intentionally empty. Calling
 * {@link Platform#exit()} after each test class would break all subsequent
 * test classes. The platform stays alive until the test JVM terminates.</p>
 */
public abstract class JavaFxTestBase
{
    static private final AtomicBoolean platformStarted = new AtomicBoolean(false);

    @BeforeAll
    static void startJavaFxPlatform()
    {
        System.setProperty("glass.platform", "Monocle");
        System.setProperty("monocle.platform", "Headless");
        System.setProperty("prism.order", "sw");
        System.setProperty("java.awt.headless", "true");

        if (platformStarted.compareAndSet(false, true))
        {
            Platform.startup(() ->
            {
            });
        }
    }

    @AfterAll
    static void stopJavaFxPlatform()
    {
        // Intentionally empty: JavaFX must remain available to every test
        // class in the same JVM. Platform.exit() would prevent the next
        // test class from starting the platform again.
    }
}

