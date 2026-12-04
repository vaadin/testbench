/**
 * Copyright (C) 2000-2026 Vaadin Ltd
 *
 * This program is available under Vaadin Commercial License and Service Terms.
 *
 * See <https://vaadin.com/commercial-license-and-service-terms> for the full
 * license.
 */
package com.vaadin.testUI;

import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.dom.Element;
import com.vaadin.flow.router.Route;

@Route("BlurView")
public class BlurView extends Div {

    private final Div log = new Div();

    public BlurView() {
        log.setId("blur-log");

        Input input = new Input();
        input.setId("input");
        logBlur(input.getElement());

        Input otherInput = new Input();
        otherInput.setId("other-input");
        logBlur(otherInput.getElement());

        Input childInput = new Input();
        childInput.setId("child-input");
        logBlur(childInput.getElement());
        Div field = new Div(childInput);
        field.setId("field");

        Div shadowHost = new Div();
        shadowHost.setId("shadow-host");
        Element innerHost = new Element("div");
        Element shadowInput = new Element("input");
        shadowInput.setAttribute("id", "shadow-input");
        logBlur(shadowInput);
        innerHost.attachShadow().appendChild(shadowInput);
        shadowHost.getElement().attachShadow().appendChild(innerHost);

        add(input, otherInput, field, shadowHost, log);
    }

    private void logBlur(Element element) {
        element.addEventListener("blur", e -> log.setText(
                log.getText() + "blur " + element.getAttribute("id") + ";"));
    }
}
