/**
 * Copyright (C) 2000-2026 Vaadin Ltd
 *
 * This program is available under Vaadin Commercial License and Service Terms.
 *
 *
 * See <https://vaadin.com/commercial-license-and-service-terms> for the full
 * license.
 */
package com.vaadin.testbench.unit.internal

import com.example.base.ErrorView
import com.example.base.HelloWorldView
import com.example.base.ParametrizedView
import com.example.base.WelcomeView
import com.example.base.child.ChildView
import com.example.base.navigation.NavigationPostponeView
import com.example.base.signals.SignalsView
import com.github.mvysny.dynatest.DynaNodeGroup
import com.github.mvysny.dynatest.DynaTestDsl
import com.github.mvysny.dynatest.expectThrows
import com.testapp.MyRouteNotFoundError
import com.vaadin.flow.component.Component
import com.vaadin.flow.component.UI
import com.vaadin.flow.router.HasErrorParameter
import com.vaadin.flow.router.NotFoundException
import com.vaadin.flow.router.RouteAccessDeniedError
import com.vaadin.flow.router.RouteNotFoundError
import com.vaadin.flow.server.VaadinContext
import com.vaadin.flow.server.startup.ApplicationRouteRegistry
import com.vaadin.testbench.unit.mocks.MockVaadinHelper
import com.vaadin.testbench.unit.viewscan.byannotatedclass.ViewPackagesTestView
import java.net.URL
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import javax.tools.ToolProvider
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
import kotlin.test.expect


val allViews: Set<Class<out Component>> = setOf<Class<out Component>>(
        HelloWorldView::class.java, WelcomeView::class.java,
        ParametrizedView::class.java, ChildView::class.java, NavigationPostponeView::class.java,
        ViewPackagesTestView::class.java, SignalsView::class.java)
val allErrorRoutes: Set<Class<out HasErrorParameter<*>>> = setOf(ErrorView::class.java, MockRouteNotFoundError::class.java, MockInternalSeverError::class.java)

@DynaTestDsl
fun DynaNodeGroup.routesTestBatch() {
    afterEach { MockVaadin.tearDown() }

    // TODO: restrict scan until we have component wrapper test views on this codebase
    val packagesToScan = arrayOf("com.example.base", "com.vaadin.testbench.unit.viewscan",
            "com.vaadin.testbench.unit.viewscan4")

    test("All views discovered") {
        val routes: Routes = Routes().autoDiscoverViews(*packagesToScan)
        expect(allViews) { routes.routes.toSet() }
        expect(allErrorRoutes) { routes.errorRoutes.toSet() }
    }

    test("calling autoDiscoverViews() multiple times won't fail") {
        expect(allViews) { Routes().autoDiscoverViews(*packagesToScan).routes }
        expect(allViews) { Routes().autoDiscoverViews(*packagesToScan).routes }
    }

    // https://github.com/mvysny/karibu-testing/issues/50
    test("app-specific NotFoundException handler removes MockRouteNotFoundError") {
        val routes: Routes = Routes().autoDiscoverViews("com.example.base", "com.testapp", "com.vaadin.flow.router")
        expect(setOf(ErrorView::class.java, MockInternalSeverError::class.java, MyRouteNotFoundError::class.java, RouteNotFoundError::class.java, RouteAccessDeniedError::class.java)) { routes.errorRoutes.toSet() }
        // make sure that Vaadin initializes properly with this set of views
        MockVaadin.setup(routes)
    }

    test("PWA is ignored by default") {
        val routes: Routes = Routes().autoDiscoverViews("com.example.base")
        val ctx: VaadinContext = MockVaadinHelper.createMockVaadinContext()
        routes.register(ctx)
        expect(null) {
            @Suppress("DEPRECATION")
            ApplicationRouteRegistry.getInstance(ctx).pwaConfigurationClass
        }
    }

    test("PWA is discovered properly if need be") {
        val routes: Routes = Routes().autoDiscoverViews("com.example.base")
        routes.skipPwaInit = false
        val ctx: VaadinContext = MockVaadinHelper.createMockVaadinContext()
        routes.register(ctx)
        expect(WelcomeView::class.java) {
            @Suppress("DEPRECATION")
            ApplicationRouteRegistry.getInstance(ctx).pwaConfigurationClass
        }
    }

    test("MockRouteNotFoundError is called when the route doesn't exist and it contains informative error message") {
        val routes: Routes = Routes().autoDiscoverViews("com.example.base")
        MockVaadin.setup(routes)
        UI.getCurrent().navigate("A_VIEW_THAT_DOESNT_EXIST")
        val view = UI.getCurrent().internals.activeRouterTargetsChain.first();
        expect(MockRouteNotFoundError::class.java) {
            view::class.java
        }
        expectThrows(NotFoundException::class, "No route found for 'A_VIEW_THAT_DOESNT_EXIST': Couldn't find route for 'A_VIEW_THAT_DOESNT_EXIST'\nAvailable routes:") {
            throw (view as MockRouteNotFoundError).cause!!
        }
        expect(true) {
            val errorMessage = view.element.textRecursively2
            errorMessage.contains("Could not navigate to 'A_VIEW_THAT_DOESNT_EXIST'")
        }
    }

    test("merge routes") {
        val routes1 = Routes(mutableSetOf(HelloWorldView::class.java, WelcomeView::class.java,
                ViewPackagesTestView::class.java, SignalsView::class.java),
                mutableSetOf(ErrorView::class.java))
        val routes2 = Routes(mutableSetOf(ParametrizedView::class.java, ChildView::class.java, NavigationPostponeView::class.java),
                mutableSetOf(MockRouteNotFoundError::class.java, MockInternalSeverError::class.java))
        val merged = routes1.merge(routes2);
        expect(allViews) { merged.routes.toSet() }
        expect(allErrorRoutes) { merged.errorRoutes.toSet() }
    }

    test("views only the context class loader sees are discovered through it without being initialized") {
        val classes: Path = Files.createTempDirectory("routes-fixture")
        try {
            URLClassLoader(arrayOf(compileContextLoaderFixture(classes).toUri().toURL()),
                    Routes::class.java.classLoader).use { fixture ->
                // FixtureView's static initializer throws, so this fails if a
                // discovered class is initialized
                val routes: Routes = withContextClassLoader(fixture) {
                    Routes().autoDiscoverViews(contextLoaderPackage)
                }
                expect(setOf(fixture.loadClass("$contextLoaderPackage.FixtureView"))) {
                    routes.routes.toSet()
                }
                // FixtureNotFound implements HasErrorParameter only through
                // its superclass, and replaces MockRouteNotFoundError.
                // ClassGraph 4 also reports that external superclass.
                expect(setOf(fixture.loadClass("$contextLoaderPackage.FixtureNotFound"),
                        RouteNotFoundError::class.java, MockInternalSeverError::class.java)) {
                    routes.errorRoutes.toSet()
                }
            }
        } finally {
            classes.toFile().deleteRecursively()
        }
    }

    test("views the context class loader sees are loaded through it rather than the class loader of Routes") {
        val testClasses = HelloWorldView::class.java.protectionDomain.codeSource.location
        ChildFirstClassLoader(testClasses, "com.example.base", Routes::class.java.classLoader).use { childFirst ->
            val routes: Routes = withContextClassLoader(childFirst) {
                Routes().autoDiscoverViews("com.example.base")
            }
            expect(baseViews.map { it.name }.toSet()) { routes.routes.map { it.name }.toSet() }
            expect(setOf(childFirst)) { routes.routes.map { it.classLoader }.toSet() }
            expect(childFirst) { routes.errorRoutes.single { it.name == ErrorView::class.java.name }.classLoader }
        }
    }

    test("without a context class loader, views are loaded by the class loader of Routes") {
        val routes: Routes = withContextClassLoader(null) {
            Routes().autoDiscoverViews("com.example.base")
        }
        expect(baseViews) { routes.routes.toSet() }
        expect(allErrorRoutes) { routes.errorRoutes.toSet() }
    }
}

private val baseViews: Set<Class<out Component>> = allViews - ViewPackagesTestView::class.java

/**
 * Defines the classes of the given package itself, from the given URL, rather
 * than asking its parent first, so that a class both loaders see is defined by
 * this one.
 */
private class ChildFirstClassLoader(url: URL, private val packageName: String, parent: ClassLoader)
    : URLClassLoader(arrayOf(url), parent) {
    override fun loadClass(name: String, resolve: Boolean): Class<*> {
        if (!name.startsWith("$packageName.")) {
            return super.loadClass(name, resolve)
        }
        synchronized(getClassLoadingLock(name)) {
            return findLoadedClass(name) ?: findClass(name)
        }
    }
}

private const val contextLoaderPackage = "com.vaadin.testbench.unit.dontscan.contextloader"

private fun <T> withContextClassLoader(loader: ClassLoader?, block: () -> T): T {
    val thread = Thread.currentThread()
    val original = thread.contextClassLoader
    thread.contextClassLoader = loader
    try {
        return block()
    } finally {
        thread.contextClassLoader = original
    }
}

/**
 * Compiles a route view and an error view into a package that only a class
 * loader over the returned directory can see.
 */
private fun compileContextLoaderFixture(classes: Path): Path {
    val sources = classes.resolve("src").createDirectories()
    val out = classes.resolve("out").createDirectories()
    val fixtureSources = mapOf("FixtureView" to """
        @com.vaadin.flow.router.Route("context-loader-fixture")
        @com.vaadin.flow.component.Tag("div")
        public class FixtureView extends com.vaadin.flow.component.Component {
            static {
                if (Boolean.TRUE) {
                    throw new IllegalStateException("FixtureView must not be initialized");
                }
            }
        }
    """, "FixtureNotFound" to """
        public class FixtureNotFound extends com.vaadin.flow.router.RouteNotFoundError {
        }
    """)
    val files = fixtureSources.map { (name, source) ->
        sources.resolve("$name.java").apply {
            writeText("package $contextLoaderPackage;\n" + source.trimIndent())
        }.toString()
    }
    val args = listOf("-d", out.toString(), "-cp", System.getProperty("java.class.path")) + files
    expect(0, "Compiling the fixture failed") {
        ToolProvider.getSystemJavaCompiler().run(null, null, null, *args.toTypedArray())
    }
    return out
}
