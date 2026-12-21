/*
 * Copyright (C) 2020-2026 Vaadin Ltd
 *
 * This program is available under Commercial Vaadin Developer License
 * 4.0 (CVDLv4).
 *
 *
 * For the full License, see <https://vaadin.com/license/cvdl-4.0>.
 */

package com.vaadin.testbench.unit.internal

import kotlin.test.expect
import com.vaadin.flow.component.Tag
import com.vaadin.flow.component.button.Button
import com.vaadin.flow.component.littemplate.LitTemplate
import com.vaadin.flow.component.polymertemplate.PolymerTemplate
import com.vaadin.flow.component.polymertemplate.TemplateParser
import com.vaadin.flow.server.VaadinService
import com.vaadin.flow.templatemodel.TemplateModel
import com.github.mvysny.dynatest.DynaTest
import com.github.mvysny.dynatest.expectThrows
import com.vaadin.flow.component.Component
import org.jsoup.nodes.Element

class AllTests : DynaTest({

    beforeEach { MockVaadin.setup() }
    afterEach { MockVaadin.tearDown() }


    test("Component.isTemplate") {
        expect(false) { Button("foo").isTemplate }
        expect(true) { MyLitTemplate().isTemplate }
        expect(true) { MyPolymerTemplate().isTemplate }
    }

    group("loadClass") {
        test("a class that is not of the given type is refused") {
            expectThrows<IllegalArgumentException>("Class java.lang.String is not assignable to com.vaadin.flow.component.Component") {
                loadClass(String::class.java.name, Component::class.java)
            }
        }

        test("a class no class loader can load is refused") {
            expectThrows<IllegalArgumentException>("Could not load class com.example.DoesNotExist") {
                loadClass("com.example.DoesNotExist", Component::class.java)
            }
        }

        test("a linkage error from the context class loader is kept when the fallback fails too") {
            val linkageError = NoClassDefFoundError("com/example/Missing")
            val failingLoader = object : ClassLoader(null) {
                override fun loadClass(name: String, resolve: Boolean): Class<*> = throw linkageError
            }
            val thread = Thread.currentThread()
            val original = thread.contextClassLoader
            thread.contextClassLoader = failingLoader
            try {
                val e = expectThrows<IllegalArgumentException>("Could not load class com.example.DoesNotExist") {
                    loadClass("com.example.DoesNotExist", Component::class.java)
                }
                expect(listOf<Throwable>(linkageError)) { e.suppressed.toList() }
            } finally {
                thread.contextClassLoader = original
            }
        }
    }

})

internal interface MyModel : TemplateModel
internal class MyTemplateParser : TemplateParser {
    override fun getTemplateContent(
        clazz: Class<out PolymerTemplate<*>>?,
        tag: String?,
        service: VaadinService?
    ): TemplateParser.TemplateData {
        return TemplateParser.TemplateData("", Element(tag!!))
    }

}
@Tag("my-polymer")
internal class MyPolymerTemplate : PolymerTemplate<MyModel>(MyTemplateParser()) {

}
@Tag("my-lit")
internal class MyLitTemplate : LitTemplate()