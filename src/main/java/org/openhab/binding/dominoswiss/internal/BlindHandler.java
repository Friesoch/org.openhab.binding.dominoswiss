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
import org.openhab.core.thing.Thing;

/**
 * The {@link BlindHandler} is responsible for handling commands, which are sent to one of
 * the channels of a single blind (rollershutter), and for reacting to {@code FssReceive}
 * telegrams (e.g. from a handheld transmitter) that the eGate reports for this blind's id.
 *
 * All the actual logic is shared with {@link GroupHandler} via
 * {@link AbstractDominoswissActorHandler}.
 *
 * @author Frieso Aeschbacher - Initial contribution
 */
@NonNullByDefault
public class BlindHandler extends AbstractDominoswissActorHandler {

    public BlindHandler(Thing thing) {
        super(thing);
    }

    @Override
    protected String readIdFromConfig() {
        return getConfigAs(BlindConfig.class).id;
    }
}
