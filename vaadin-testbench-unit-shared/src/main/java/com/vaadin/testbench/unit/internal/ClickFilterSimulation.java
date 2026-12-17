/**
 * Copyright (C) 2000-2026 Vaadin Ltd
 *
 * This program is available under Vaadin Commercial License and Service Terms.
 *
 * See <https://vaadin.com/commercial-license-and-service-terms> for the full
 * license.
 */
package com.vaadin.testbench.unit.internal;

import com.vaadin.flow.component.ClickNotifier.ClickFiltersJs;
import com.vaadin.flow.dom.DomEventFilter;

/**
 * Simulates the click filters that {@code ClickNotifier} declared for its
 * single click and double click listeners before they used the built-in
 * filters, see {@link BuiltInFilterSimulation}.
 * <p>
 * For internal use only.
 */
final class ClickFilterSimulation extends DeclaredFunctionSimulation
        implements ClickFiltersJs {

    ClickFilterSimulation(ClientDomEvent event) {
        super(event);
    }

    @Override
    public DomEventFilter isClickCountBetween(int min, int max) {
        return answer(
                BuiltInFilterSimulation.isClickCountBetween(event(), min, max));
    }
}
