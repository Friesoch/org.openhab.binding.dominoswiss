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

import static org.openhab.binding.dominoswiss.internal.DominoswissBindingConstants.*;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.thing.Bridge;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.ThingStatusInfo;
import org.openhab.core.thing.ThingUID;
import org.openhab.core.thing.binding.BaseThingHandler;
import org.openhab.core.thing.binding.ThingHandler;
import org.openhab.core.types.Command;
import org.openhab.core.types.RefreshType;
import org.openhab.core.types.StopMoveType;
import org.openhab.core.types.UpDownType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The {@link AbstractDominoswissActorHandler} bundles everything that is identical between
 * a single blind ({@link BlindHandler}) and a group of blinds ({@link GroupHandler}):
 * <ul>
 * <li>registration of the configured id on the eGate bridge, so incoming {@code FssReceive}
 * telegrams can be dispatched back to this thing,</li>
 * <li>sending of all "action" channels ({@code pulseUp}, {@code pulseDown},
 * {@code continuousUp}, {@code continuousDown}, {@code stop}, {@code shutter}, {@code tilt},
 * {@code tiltUp}, {@code tiltDown}),</li>
 * <li>the default reaction to a received {@code FssReceive} telegram: firing the
 * {@code handheldTransmitterEvent} trigger channel and mirroring a rough position onto the
 * {@code shutter} state channel.</li>
 * </ul>
 *
 * @author Frieso Aeschbacher - Initial contribution
 */
@NonNullByDefault
public abstract class AbstractDominoswissActorHandler extends BaseThingHandler implements DominoswissActorHandler {

    private final Logger logger = LoggerFactory.getLogger(AbstractDominoswissActorHandler.class);

    protected String id = "";

    private @Nullable EGateHandler eGateHandler;

    protected AbstractDominoswissActorHandler(Thing thing) {
        super(thing);
    }

    /**
     * @return the id ("Speicherplatz") configured for this thing, as read from its
     *         thing-specific configuration class ({@link BlindConfig} / {@link GroupConfig}).
     */
    protected abstract String readIdFromConfig();

    @Override
    public String getId() {
        return id;
    }

    @Override
    public ThingUID getThingUID() {
        return getThing().getUID();
    }

    protected @Nullable EGateHandler getEGateHandler() {
        return eGateHandler;
    }

    @Override
    public void initialize() {
        String configuredId = readIdFromConfig();
        if (configuredId.isBlank()) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.CONFIGURATION_ERROR, "id must not be empty");
            return;
        }
        this.id = configuredId;

        Bridge bridge = getBridge();
        if (bridge == null) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.BRIDGE_UNINITIALIZED, "No eGate bridge configured");
            return;
        }
        ThingHandler handler = bridge.getHandler();
        if (!(handler instanceof EGateHandler)) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.BRIDGE_UNINITIALIZED, "eGate bridge not initialized");
            return;
        }
        EGateHandler localEGateHandler = (EGateHandler) handler;
        this.eGateHandler = localEGateHandler;
        localEGateHandler.registerActor(this.id, this);

        ThingStatus bridgeStatus = bridge.getStatus();
        if (bridgeStatus == ThingStatus.ONLINE) {
            updateStatus(ThingStatus.ONLINE);
        } else {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.BRIDGE_OFFLINE);
        }
    }

    @Override
    public void bridgeStatusChanged(ThingStatusInfo bridgeStatusInfo) {
        if (bridgeStatusInfo.getStatus() == ThingStatus.ONLINE) {
            updateStatus(ThingStatus.ONLINE);
        } else {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.BRIDGE_OFFLINE);
        }
    }

    @Override
    public void dispose() {
        EGateHandler localEGateHandler = this.eGateHandler;
        if (localEGateHandler != null) {
            localEGateHandler.unregisterActor(this.id, this);
        }
        this.eGateHandler = null;
        super.dispose();
    }

    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        if (command instanceof RefreshType) {
            // none of the channels below hold a "real" state we could refresh from the device
            return;
        }
        EGateHandler handler = this.eGateHandler;
        if (handler == null) {
            updateStatus(ThingStatus.OFFLINE, ThingStatusDetail.BRIDGE_UNINITIALIZED, "eGate not available");
            logger.debug("{} has no eGate configured, ignoring command {} on channel {}", getThing().getUID(),
                    command, channelUID.getId());
            return;
        }

        switch (channelUID.getIdWithoutGroup()) {
            case CHANNEL_PULSEUP:
                handler.pulseUp(id);
                break;
            case CHANNEL_PULSEDOWN:
                handler.pulseDown(id);
                break;
            case CHANNEL_CONTINUOUSUP:
                handler.continuousUp(id);
                break;
            case CHANNEL_CONTINUOUSDOWN:
                handler.continuousDown(id);
                break;
            case CHANNEL_STOP:
                handler.stop(id);
                break;
            case CHANNEL_SHUTTER:
                handleShutterCommand(handler, command);
                break;
            case CHANNEL_TILT:
                handleTiltShutterCommand(handler, command);
                break;
            case CHANNEL_TILTUP:
                safeTiltUp(handler);
                break;
            case CHANNEL_TILTDOWN:
                safeTiltDown(handler);
                break;
            default:
                logger.debug("{} got command {} on unhandled channel {}", getThing().getUID(), command,
                        channelUID.getId());
                break;
        }
    }

    private void handleShutterCommand(EGateHandler handler, Command command) {
        if (command instanceof UpDownType) {
            if (command == UpDownType.UP) {
                handler.continuousUp(id);
            } else {
                handler.continuousDown(id);
            }
        } else if (command instanceof StopMoveType) {
            if (command == StopMoveType.STOP) {
                handler.stop(id);
            }
        } else {
            logger.debug("{} shutter channel got unsupported command {}", getThing().getUID(), command);
        }
    }

    private void handleTiltShutterCommand(EGateHandler handler, Command command) {
        if (command instanceof UpDownType) {
            if (command == UpDownType.UP) {
                handler.pulseUp(id);
            } else {
                handler.pulseDown(id);
            }
        } else if (command instanceof StopMoveType) {
            if (command == StopMoveType.STOP) {
                handler.stop(id);
            }
        } else {
            logger.debug("{} tilt channel got unsupported command {}", getThing().getUID(), command);
        }
    }

    private void safeTiltUp(EGateHandler handler) {
        try {
            handler.tiltUp(id);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.debug("{} tiltUp interrupted", getThing().getUID());
        }
    }

    private void safeTiltDown(EGateHandler handler) {
        try {
            handler.tiltDown(id);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.debug("{} tiltDown interrupted", getThing().getUID());
        }
    }

    /**
     * Default handling of an incoming {@code FssReceive} telegram (e.g. triggered by a
     * handheld transmitter): fire the {@code handheldTransmitterEvent} trigger channel and
     * mirror a rough resulting direction onto the {@code shutter} state channel.
     * {@link GroupHandler} overrides this to additionally fan the very same event out to
     * its member blinds.
     */
    @Override
    public void handleFssReceive(DominoswissCommand command, int value) {
        logger.debug("{} received FssReceive command {} (value={}) for id {}", getThing().getUID(), command, value,
                id);
        triggerChannel(CHANNEL_HANDHELD_TRANSMITTER_EVENT, toEventPayload(command));
        mirrorShutterState(command);
    }

    private static String toEventPayload(DominoswissCommand command) {
        switch (command) {
            case PULSE_UP:
                return EVENT_PULSE_UP;
            case PULSE_DOWN:
                return EVENT_PULSE_DOWN;
            case CONTINUOUS_UP:
                return EVENT_CONTINUOUS_UP;
            case CONTINUOUS_DOWN:
            case CONTINUOUS_DOWN2:
                return EVENT_CONTINUOUS_DOWN;
            case STOP:
                return EVENT_STOP;
            case TOGGLE:
                return EVENT_TOGGLE;
            default:
                return EVENT_UNKNOWN + "_" + command.name();
        }
    }

    private void mirrorShutterState(DominoswissCommand command) {
        switch (command) {
            case PULSE_UP:
            case CONTINUOUS_UP:
                updateState(CHANNEL_SHUTTER, UpDownType.UP);
                break;
            case PULSE_DOWN:
            case CONTINUOUS_DOWN:
            case CONTINUOUS_DOWN2:
                updateState(CHANNEL_SHUTTER, UpDownType.DOWN);
                break;
            case STOP:
            default:
                // Dominoswiss blinds report no absolute position, so a "Stop" (or any other
                // command we do not explicitly map) intentionally leaves the last mirrored
                // UP/DOWN state untouched - only the trigger channel signals the raw event.
                break;
        }
    }
}
