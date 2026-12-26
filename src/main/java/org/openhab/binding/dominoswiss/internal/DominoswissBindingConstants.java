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
import org.openhab.core.thing.ThingTypeUID;

/**
 * The {@link DominoswissBindingConstants} class defines common constants, which are
 * used across the whole binding.
 *
 * @author Frieso Aeschbacher - Initial contribution
 */
@NonNullByDefault
public class DominoswissBindingConstants {

    public static final String BINDING_ID = "dominoswiss";

    // -- Thing type UIDs --
    public static final ThingTypeUID THING_TYPE_EGATE = new ThingTypeUID(BINDING_ID, "egate");
    public static final ThingTypeUID THING_TYPE_BLIND = new ThingTypeUID(BINDING_ID, "blind");
    public static final ThingTypeUID THING_TYPE_GROUP = new ThingTypeUID(BINDING_ID, "group");

    // -- Channel IDs: eGate bridge --
    public static final String CHANNEL_GETCONFIG = "getconfig";

    // -- Channel IDs: shared between "blind" and "group" (sending) --
    public static final String CHANNEL_PULSEUP = "pulseUp";
    public static final String CHANNEL_PULSEDOWN = "pulseDown";
    public static final String CHANNEL_CONTINUOUSUP = "continuousUp";
    public static final String CHANNEL_CONTINUOUSDOWN = "continuousDown";
    public static final String CHANNEL_STOP = "stop";
    public static final String CHANNEL_SHUTTER = "shutter";
    public static final String CHANNEL_TILT = "shutterTilt";
    public static final String CHANNEL_TILTUP = "tiltUp";
    public static final String CHANNEL_TILTDOWN = "tiltDown";

    // -- Channel ID: shared between "blind" and "group" (receiving, NEW) --
    /**
     * Trigger channel that fires whenever the eGate reports an FssReceive telegram
     * (i.e. a physical handheld transmitter - "Handsender" - was operated) for the
     * id (or, in case of a group, for the group-id or one of its members).
     */
    public static final String CHANNEL_HANDHELD_TRANSMITTER_EVENT = "handheldTransmitterEvent";

    // -- Trigger event payloads for CHANNEL_HANDHELD_TRANSMITTER_EVENT --
    public static final String EVENT_PULSE_UP = "PULSE_UP";
    public static final String EVENT_PULSE_DOWN = "PULSE_DOWN";
    public static final String EVENT_CONTINUOUS_UP = "CONTINUOUS_UP";
    public static final String EVENT_CONTINUOUS_DOWN = "CONTINUOUS_DOWN";
    public static final String EVENT_STOP = "STOP";
    public static final String EVENT_TOGGLE = "TOGGLE";
    public static final String EVENT_UNKNOWN = "UNKNOWN";

    // -- Common command-channel command strings (used in things files / sitemaps) --
    public static final String UP = "UP";
    public static final String DOWN = "DOWN";
    public static final String SHUTTER = "shutter";
    public static final String SHUTTERTILT = "shutterTilt";
    public static final String TILTUP = "tiltUp";
    public static final String TILTDOWN = "tiltDown";
}
