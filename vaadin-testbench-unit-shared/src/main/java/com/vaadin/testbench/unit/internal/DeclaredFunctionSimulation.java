/**
 * Copyright (C) 2000-2026 Vaadin Ltd
 *
 * This program is available under Vaadin Commercial License and Service Terms.
 *
 * See <https://vaadin.com/commercial-license-and-service-terms> for the full
 * license.
 */
package com.vaadin.testbench.unit.internal;

import com.vaadin.flow.dom.DomEventData;
import com.vaadin.flow.dom.DomEventFilter;
import com.vaadin.flow.js.JsCall;

/**
 * A Java simulation of a JavaScript function that a {@code @JsDefinition}
 * interface declares as a filter or as event data of a DOM event listener,
 * which the browser runs when the event occurs.
 * <p>
 * A simulation implements the definition interface and runs the declared
 * function against one {@link ClientDomEvent}. The methods of the interface
 * return the {@link DomEventFilter} or {@link DomEventData} that the server
 * registers, not the value the function returns in the browser, so a method
 * hands that value to {@link #answer(Object)} instead and returns what it
 * returns:
 *
 * <pre>
 * public DomEventFilter isButton(int button) {
 *     return answer(Double.valueOf(button).equals(event().property("button")));
 * }
 * </pre>
 * <p>
 * A method whose function cannot be simulated without a browser returns
 * {@link #unsupported()} instead.
 * <p>
 * Simulations are registered in {@link ClientDomEvent}, by the definition
 * interface they simulate.
 * <p>
 * For internal use only.
 */
abstract class DeclaredFunctionSimulation {

    private final ClientDomEvent event;
    private Object value;
    private boolean unsupported;

    /**
     * Creates a simulation that runs against the given event.
     *
     * @param event
     *            the event the declared function runs for, not {@code null}
     */
    protected DeclaredFunctionSimulation(ClientDomEvent event) {
        this.event = event;
    }

    /**
     * Gets the event the declared function runs for.
     *
     * @return the event, not {@code null}
     */
    protected final ClientDomEvent event() {
        return event;
    }

    /**
     * Records the value that the declared function returns in the browser.
     *
     * @param value
     *            the value, a {@link Boolean}, {@link Double} or
     *            {@link String}, or {@code null} for {@code undefined}
     * @param <T>
     *            the return type of the simulated method
     * @return {@code null}, to be returned by the simulated method
     */
    protected final <T> T answer(Object value) {
        this.value = value;
        return null;
    }

    /**
     * Marks the called function as one that cannot be simulated without a
     * browser. A method of the definition interface that this simulation does
     * not support returns what this returns.
     *
     * @param <T>
     *            the return type of the simulated method
     * @return {@code null}, to be returned by the simulated method
     */
    protected final <T> T unsupported() {
        this.unsupported = true;
        return null;
    }

    /**
     * Runs a call of the simulated definition interface on this simulation.
     *
     * @param call
     *            the call of the declared function, not {@code null}
     * @return {@code true} if the call was simulated, {@code false} if the
     *         called method is {@link #unsupported()}
     */
    final boolean run(JsCall call) {
        call.invokeOn(this);
        return !unsupported;
    }

    /**
     * Gets the value recorded with {@link #answer(Object)}.
     *
     * @return the value, or {@code null} for {@code undefined}
     */
    final Object value() {
        return value;
    }
}
