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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.thing.Thing;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The {@link GroupHandler} represents a Dominoswiss group-address ("Gruppen-ID"). Sending
 * works exactly like a single blind (the group's own id is transmitted). Receiving is where
 * the group differs: whenever the eGate reports an {@code FssReceive} telegram for the
 * group's own id, the very same event is - in addition to updating the group thing itself -
 * applied to every one of its configured member blinds, exactly as if each of them had been
 * addressed directly.
 *
 * @author Frieso Aeschbacher - Initial contribution
 */
@NonNullByDefault
public class GroupHandler extends AbstractDominoswissActorHandler {

    private final Logger logger = LoggerFactory.getLogger(GroupHandler.class);

    private List<String> memberIds = Collections.emptyList();

    public GroupHandler(Thing thing) {
        super(thing);
    }

    @Override
    protected String readIdFromConfig() {
        return getConfigAs(GroupConfig.class).id;
    }

    @Override
    public void initialize() {
        this.memberIds = parseMembers(getConfigAs(GroupConfig.class).members);
        super.initialize();
    }

    private static List<String> parseMembers(@Nullable String members) {
        List<String> result = new ArrayList<>();
        if (members == null || members.isBlank()) {
            return result;
        }
        for (String part : members.split(",")) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                result.add(trimmed);
            }
        }
        return result;
    }

    @Override
    public void handleFssReceive(DominoswissCommand command, int value) {
        // update the group thing itself (trigger channel + shutter mirroring)
        super.handleFssReceive(command, value);

        // fan the very same event out to every configured member blind
        EGateHandler eGateHandler = getEGateHandler();
        if (eGateHandler == null) {
            logger.debug("Group {} cannot fan out FssReceive to members, no eGate available", getThing().getUID());
            return;
        }
        for (String memberId : memberIds) {
            DominoswissActorHandler memberHandler = eGateHandler.getRegisteredActor(memberId);
            if (memberHandler == null) {
                logger.debug("Group {} has member id {} which is not (yet) registered on the eGate",
                        getThing().getUID(), memberId);
                continue;
            }
            if (memberHandler == this) {
                // avoid accidental self-reference / infinite recursion if a group lists its own id
                continue;
            }
            memberHandler.handleFssReceive(command, value);
        }
    }
}
