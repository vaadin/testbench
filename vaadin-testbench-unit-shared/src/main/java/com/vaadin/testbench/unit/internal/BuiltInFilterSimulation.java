/**
 * Copyright (C) 2000-2026 Vaadin Ltd
 *
 * This program is available under Vaadin Commercial License and Service Terms.
 *
 * See <https://vaadin.com/commercial-license-and-service-terms> for the full
 * license.
 */
package com.vaadin.testbench.unit.internal;

import java.util.Arrays;
import java.util.List;

import com.vaadin.flow.dom.DomEventFilter;
import com.vaadin.flow.js.JsCall;

/**
 * Simulates the built-in filters that the {@link DomEventFilter} factories
 * declare, e.g. {@link DomEventFilter#isClickCountBetween(int, int)}, which are
 * used by the single click and double click listeners of {@code ClickNotifier}.
 * <p>
 * The interface that declares them is not accessible outside of Flow, so the
 * call is dispatched on its method name rather than run on an implementation.
 * Only the filters that read properties of the event are simulated. The filters
 * that inspect the composed path of the event are not, as only the element the
 * event is dispatched on is simulated.
 * <p>
 * For internal use only.
 */
final class BuiltInFilterSimulation extends DeclaredFunctionSimulation {

    /**
     * The interface that declares the built-in filters.
     */
    static final Class<?> DEFINITION_TYPE = DomEventFilter.isButton(0)
            .getDeclaredCall().definitionType();

    BuiltInFilterSimulation(ClientDomEvent event) {
        super(event);
    }

    @Override
    boolean simulate(JsCall call) {
        List<Object> arguments = call.arguments();
        ClientDomEvent event = event();
        switch (call.methodName()) {
        // event.button === $0
        case "isButton" ->
            answer(Double.valueOf(((Number) arguments.get(0)).doubleValue())
                    .equals(event.property("button")));
        // $0.includes(event.key)
        case "isKey" -> answer(Arrays.asList((Object[]) arguments.get(0))
                .contains(event.property("key")));
        // $0.includes(event.code)
        case "isCode" -> answer(Arrays.asList((Object[]) arguments.get(0))
                .contains(event.property("code")));
        // event.detail >= $0 && event.detail <= $1
        case "isClickCountBetween" -> answer(isClickCountBetween(event,
                ((Number) arguments.get(0)).intValue(),
                ((Number) arguments.get(1)).intValue()));
        default -> {
            return false;
        }
        }
        return true;
    }

    /**
     * Gets whether the click count of the event, its {@code detail}, is within
     * the given range. Like {@code event.detail >= min && event.detail <= max}
     * in the browser, it is {@code false} when {@code detail} is undefined.
     *
     * @param event
     *            the event, not {@code null}
     * @param min
     *            the smallest matching click count
     * @param max
     *            the largest matching click count
     * @return {@code true} if the click count is within the range
     */
    static boolean isClickCountBetween(ClientDomEvent event, int min, int max) {
        return event.property("detail") instanceof Double detail
                && detail >= min && detail <= max;
    }
}
