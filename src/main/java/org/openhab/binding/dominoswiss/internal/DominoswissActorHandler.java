/**
 * Copyright (c) 2010-2026 Contributors to the openHAB project
 *
 * See the NOTICE file(s) distributed with this work for additional
 * information.
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0
 *
 * SPDX-License-Identifier: EPL-2.0
 */
package org.openhab.binding.dominoswiss.internal;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.openhab.core.thing.ThingUID;

/**
 * Common contract implemented by every thing that can be registered on the eGate under
 * an id ("Speicherplatz") - currently {@code BlindHandler} and {@code GroupHandler}.
 * The {@link EGateHandler} keeps a registry of {@code id -> DominoswissActorHandler} and
 * uses it to dispatch incoming {@code FssReceive} telegrams to the correct thing(s).
 *
 * @author Frieso Aeschbacher - Initial contribution
 */
@NonNullByDefault
public interface DominoswissActorHandler {

    /**
     * @return the Dominoswiss id ("Speicherplatz") this handler is registered under
     */
    String getId();

    /**
     * @return the {@link ThingUID} of the thing behind this handler
     */
    ThingUID getThingUID();

    /**
     * Called by the {@link EGateHandler} whenever it receives an {@code FssReceive}
     * telegram (Instruction 2) whose id matches {@link #getId()} - typically because a
     * physical handheld transmitter learned onto that storage place was operated.
     *
     * @param command the decoded Dominoswiss command
     * @param value the command-specific value (e.g. dimmer level), 0 if not applicable
     */
    void handleFssReceive(DominoswissCommand command, int value);
}
