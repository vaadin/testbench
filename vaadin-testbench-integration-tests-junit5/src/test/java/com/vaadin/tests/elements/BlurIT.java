/**
 * Copyright (C) 2000-2026 Vaadin Ltd
 *
 * This program is available under Vaadin Commercial License and Service Terms.
 *
 * See <https://vaadin.com/commercial-license-and-service-terms> for the full
 * license.
 */
package com.vaadin.tests.elements;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;

import com.vaadin.flow.component.Component;
import com.vaadin.testUI.BlurView;
import com.vaadin.testbench.BrowserTest;
import com.vaadin.testbench.TestBenchElement;
import com.vaadin.tests.AbstractBrowserTB9Test;

public class BlurIT extends AbstractBrowserTB9Test {

    @Override
    protected Class<? extends Component> getTestView() {
        return BlurView.class;
    }

    @BeforeEach
    public void open() {
        openTestURL();
    }

    @BrowserTest
    public void blur_focusedElement_runsBlurListener() {
        TestBenchElement input = $("input").id("input");
        input.focus();

        input.blur();

        Assertions.assertFalse(input.isFocused());
        Assertions.assertEquals("blur input;", getLog());
    }

    @BrowserTest
    public void blur_focusOnChild_blursFocusedChild() {
        TestBenchElement field = $("div").id("field");
        field.$("input").id("child-input").focus();

        field.blur();

        Assertions.assertEquals("blur child-input;", getLog());
    }

    @BrowserTest
    public void blur_focusInNestedShadowRoot_blursFocusedElementInside() {
        TestBenchElement host = $("div").id("shadow-host");
        host.$("div").first().$("input").id("shadow-input").focus();

        host.blur();

        Assertions.assertEquals("blur shadow-input;", getLog());
    }

    @BrowserTest
    public void testBaseBlur_focusInNestedShadowRoot_blursFocusedElement() {
        $("div").id("shadow-host").$("div").first().$("input")
                .id("shadow-input").focus();

        blur();

        Assertions.assertEquals("blur shadow-input;", getLog());
    }

    @BrowserTest
    public void blur_focusOnOtherElement_keepsFocus() {
        TestBenchElement input = $("input").id("input");
        input.focus();

        $("input").id("other-input").blur();

        Assertions.assertTrue(input.isFocused());
        Assertions.assertEquals("", getLog());
    }

    private String getLog() {
        return $("div").id("blur-log").getText();
    }
}
