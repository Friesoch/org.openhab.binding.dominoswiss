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
import org.eclipse.jdt.annotation.Nullable;

/**
 * The {@link DominoswissCommand} enumerates all "Command" values of the Dominoswiss eGate
 * network protocol (see manual chapter VI.4.a "FssTransmit" / VI.4.b "FssReceive").
 * Every command carries a fixed "CheckNr" checksum which the eGate requires to actually
 * execute a {@code FssTransmit} - this value is not calculated at runtime, it is a
 * constant, per-command value defined by Brelag/Dominoswiss.
 *
 * The very same numeric "Command" values are also used by the eGate when it reports an
 * incoming radio telegram via {@code FssReceive} (e.g. triggered by a handheld
 * transmitter), which is why this enum is shared between sending and receiving.
 *
 * @author Frieso Aeschbacher - Initial contribution
 */
@NonNullByDefault
public enum DominoswissCommand {

    PULSE_UP(1, 3415347L),
    PULSE_DOWN(2, 2764516L),
    CONTINUOUS_UP(3, 2867016L),
    CONTINUOUS_DOWN(4, 973898L),
    STOP(5, 5408219L),
    TOGGLE(6, 3111630L),
    POS_SAVE_BOTH(15, 1779188L),
    POS_RESTORE_BOTH(16, 5810117L),
    POS_BY_VAL(17, 2196219L),
    LOCK_LEVEL_SET(20, 4917508L),
    LOCK_LEVEL_CLEAR(21, 7669942L),
    CONTINUOUS_DOWN2(22, 2108857L),
    POS_RESTORE(23, 6886678L);

    private final int value;
    private final long checkNr;

    DominoswissCommand(int value, long checkNr) {
        this.value = value;
        this.checkNr = checkNr;
    }

    /**
     * @return the numeric "Command" value used on the wire
     */
    public int getValue() {
        return value;
    }

    /**
     * @return the fixed "CheckNr" that must be sent along with this command for
     *         {@code FssTransmit} to actually be executed by the eGate
     */
    public long getCheckNr() {
        return checkNr;
    }

    /**
     * Resolves a wire "Command" value (as received via {@code FssReceive}) back to
     * the matching enum constant.
     *
     * @param value the numeric command value as sent by the eGate
     * @return the matching {@link DominoswissCommand}, or {@code null} if unknown
     */
    public static @Nullable DominoswissCommand fromValue(int value) {
        for (DominoswissCommand command : values()) {
            if (command.value == value) {
                return command;
            }
        }
        return null;
    }
}
