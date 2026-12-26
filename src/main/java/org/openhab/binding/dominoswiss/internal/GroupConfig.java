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

/**
 * Configuration of a group. A group represents a Dominoswiss group-address ("Gruppen-ID")
 * that, on the RF-level, addresses several individual blinds at once. On the eGate every
 * id (be it an individual blind or a group) has exactly one storage place ("Speicherplatz").
 *
 * @author Frieso Aeschbacher - Initial contribution
 */
@NonNullByDefault
public class GroupConfig {

    /**
     * The storage place ("Speicherplatz") on the eGate that identifies this group. This id
     * is used both to send commands (FssTransmit) and to correlate incoming FssReceive
     * telegrams (e.g. triggered by a handheld group-transmitter) back to this thing.
     */
    public String id = "";

    /**
     * Comma-separated list of the ids ("Speicherplatz") of the individual blind things
     * that belong to this group. Whenever this group receives an FssReceive telegram, the
     * very same event is additionally applied to every one of these member blinds.
     */
    public String members = "";
}
