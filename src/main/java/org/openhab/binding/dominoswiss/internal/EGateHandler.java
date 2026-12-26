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

import static org.openhab.binding.dominoswiss.internal.DominoswissBindingConstants.CHANNEL_GETCONFIG;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.eclipse.jdt.annotation.NonNullByDefault;
import org.eclipse.jdt.annotation.Nullable;
import org.openhab.core.library.types.StringType;
import org.openhab.core.thing.Bridge;
import org.openhab.core.thing.ChannelUID;
import org.openhab.core.thing.ThingStatus;
import org.openhab.core.thing.ThingStatusDetail;
import org.openhab.core.thing.binding.BaseBridgeHandler;
import org.openhab.core.types.Command;
import org.openhab.core.types.RefreshType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The {@link EGateHandler} is responsible for handling the TCP/network connection to the
 * Dominoswiss eGate, for sending {@code FssTransmit} commands on behalf of {@code blind} and
 * {@code group} things, and - newly - for continuously reading the connection and dispatching
 * unsolicited {@code FssReceive} telegrams (e.g. triggered by a handheld transmitter /
 * "Handsender") back to the correct thing(s) via a simple {@code id -> handler} registry.
 *
 * @author Frieso Aeschbacher - Initial contribution
 */
@NonNullByDefault
public class EGateHandler extends BaseBridgeHandler {

    private static final int RECONNECT_DELAY_SECONDS = 10;
    private static final int TILT_PULSE_COUNT = 3;
    private static final long TILT_PULSE_DELAY_MS = 150L;

    /** Instruction number of "FssTransmit" (controller > eGate > Dominoswiss). */
    private static final int INSTRUCTION_FSSTRANSMIT = 1;
    /** Priority used for every transmitted command (unchanged from earlier binding versions). */
    private static final int TRANSMIT_PRIORITY = 1;

    /** Instruction number of "FssReceive" as sent by the eGate, see manual chapter VI.4.b. */
    private static final String INSTRUCTION_FSSRECEIVE = "2";
    /** Alternative "instruction by name" spelling the eGate may use instead of the number. */
    private static final String NAME_FSSRECEIVE = "FssReceive";

    private final Logger logger = LoggerFactory.getLogger(EGateHandler.class);

    /** id ("Speicherplatz") -> the thing (blind or group) registered for it. */
    private final Map<String, DominoswissActorHandler> registry = new ConcurrentHashMap<>();

    private final Object writeLock = new Object();

    private DominoswissConfiguration config = new DominoswissConfiguration();

    private volatile boolean disposed;

    private volatile @Nullable Socket socket;
    private volatile @Nullable BufferedReader reader;
    private volatile @Nullable OutputStream outputStream;
    private volatile @Nullable Thread readerThread;

    public EGateHandler(Bridge bridge) {
        super(bridge);
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    @Override
    public void initialize() {
        DominoswissConfiguration cfg = getConfigAs(DominoswissConfiguration.class);
        this.config = cfg;
        this.disposed = false;

        if (cfg.ipAddress.isBlank()) {
            updateStatus(ThingStatusDetail.CONFIGURATION_ERROR, "ipAddress must not be empty");
            return;
        }

        updateStatus(ThingStatus.UNKNOWN);
        scheduler.execute(this::connect);
    }

    @Override
    public void dispose() {
        disposed = true;
        closeQuietly();
        super.dispose();
    }

    private synchronized void connect() {
        if (disposed) {
            return;
        }
        closeQuietly();
        try {
            Socket newSocket = new Socket();
            newSocket.connect(new InetSocketAddress(config.ipAddress, config.port), 5000);
            this.socket = newSocket;
            this.reader = new BufferedReader(
                    new InputStreamReader(newSocket.getInputStream(), StandardCharsets.US_ASCII));
            this.outputStream = newSocket.getOutputStream();
            updateStatus(ThingStatus.ONLINE);
            startReaderThread();
        } catch (IOException e) {
            logger.debug("Could not connect to eGate {}:{} - {}", config.ipAddress, config.port, e.getMessage());
            updateStatus(ThingStatusDetail.COMMUNICATION_ERROR, String.valueOf(e.getMessage()));
            scheduleReconnect();
        }
    }

    private void scheduleReconnect() {
        if (disposed) {
            return;
        }
        closeQuietly();
        scheduler.schedule(this::connect, RECONNECT_DELAY_SECONDS, TimeUnit.SECONDS);
    }

    private void closeQuietly() {
        Thread localReaderThread = this.readerThread;
        if (localReaderThread != null) {
            localReaderThread.interrupt();
        }
        this.readerThread = null;
        Socket localSocket = this.socket;
        if (localSocket != null) {
            try {
                localSocket.close();
            } catch (IOException e) {
                // ignore, we are closing anyway
            }
        }
        this.socket = null;
        this.reader = null;
        this.outputStream = null;
    }

    // ------------------------------------------------------------------
    // Bridge channel(s)
    // ------------------------------------------------------------------

    @Override
    public void handleCommand(ChannelUID channelUID, Command command) {
        if (command instanceof RefreshType && CHANNEL_GETCONFIG.equals(channelUID.getIdWithoutGroup())) {
            updateState(CHANNEL_GETCONFIG, new StringType(config.ipAddress + ":" + config.port));
        }
    }

    // ------------------------------------------------------------------
    // Registry (used to dispatch incoming FssReceive telegrams)
    // ------------------------------------------------------------------

    /**
     * Registers a blind or group thing under its Dominoswiss id ("Speicherplatz"), so that
     * incoming {@code FssReceive} telegrams for that id can be dispatched to it.
     */
    public void registerActor(String id, DominoswissActorHandler handler) {
        DominoswissActorHandler previous = registry.put(id, handler);
        if (previous != null && previous != handler) {
            logger.warn("eGate {}: id {} was already registered by {}, now replaced by {}", config.ipAddress, id,
                    previous.getThingUID(), handler.getThingUID());
        }
    }

    /**
     * Unregisters a blind or group thing. No-op if {@code handler} is not the currently
     * registered handler for {@code id} (e.g. it was already replaced by another thing).
     */
    public void unregisterActor(String id, DominoswissActorHandler handler) {
        registry.remove(id, handler);
    }

    /**
     * @return the thing (blind or group) currently registered for {@code id}, or {@code null}
     *         if none is registered.
     */
    public @Nullable DominoswissActorHandler getRegisteredActor(String id) {
        return registry.get(id);
    }

    // ------------------------------------------------------------------
    // Sending (FssTransmit) - called by BlindHandler / GroupHandler
    // ------------------------------------------------------------------

    public void pulseUp(String id) {
        sendFssTransmit(id, DominoswissCommand.PULSE_UP);
    }

    public void pulseDown(String id) {
        sendFssTransmit(id, DominoswissCommand.PULSE_DOWN);
    }

    public void continuousUp(String id) {
        sendFssTransmit(id, DominoswissCommand.CONTINUOUS_UP);
    }

    public void continuousDown(String id) {
        sendFssTransmit(id, DominoswissCommand.CONTINUOUS_DOWN);
    }

    public void stop(String id) {
        sendFssTransmit(id, DominoswissCommand.STOP);
    }

    /**
     * Sends 3 short pulse-up commands (150ms apart) to tilt the blind, as documented in the
     * binding's README.
     */
    public void tiltUp(String id) throws InterruptedException {
        for (int i = 0; i < TILT_PULSE_COUNT; i++) {
            pulseUp(id);
            Thread.sleep(TILT_PULSE_DELAY_MS);
        }
    }

    /**
     * Sends 3 short pulse-down commands (150ms apart) to tilt the blind, as documented in the
     * binding's README.
     */
    public void tiltDown(String id) throws InterruptedException {
        for (int i = 0; i < TILT_PULSE_COUNT; i++) {
            pulseDown(id);
            Thread.sleep(TILT_PULSE_DELAY_MS);
        }
    }

    /**
     * Sends one FssTransmit telegram (Instruction 1) in the notation the binding has always used:
     * {@code Instruction=1;ID=<id>;Command=<n>;Priority=1;CheckNr=<c>;<CR>}.
     */
    private void sendFssTransmit(String id, DominoswissCommand command) {
        String message = "Instruction=" + INSTRUCTION_FSSTRANSMIT + ";ID=" + id + ";Command=" + command.getValue()
                + ";Priority=" + TRANSMIT_PRIORITY + ";CheckNr=" + command.getCheckNr() + ";\r";
        write(message);
    }

    private void write(String message) {
        OutputStream localOutputStream = this.outputStream;
        if (localOutputStream == null) {
            logger.debug("Cannot send '{}' to eGate {}, not connected", message.trim(), config.ipAddress);
            return;
        }
        synchronized (writeLock) {
            try {
                localOutputStream.write(message.getBytes(StandardCharsets.US_ASCII));
                localOutputStream.flush();
            } catch (IOException e) {
                logger.debug("Failed to send '{}' to eGate {}: {}", message.trim(), config.ipAddress, e.getMessage());
                updateStatus(ThingStatusDetail.COMMUNICATION_ERROR, String.valueOf(e.getMessage()));
                scheduleReconnect();
            }
        }
    }

    // ------------------------------------------------------------------
    // Receiving (FssReceive) - continuously reads the socket and dispatches
    // ------------------------------------------------------------------

    private void startReaderThread() {
        Thread thread = new Thread(this::readLoop, "OH-binding-" + getThing().getUID() + "-reader");
        thread.setDaemon(true);
        this.readerThread = thread;
        thread.start();
    }

    private void readLoop() {
        BufferedReader localReader = this.reader;
        if (localReader == null) {
            return;
        }
        String problem = "Connection closed by eGate";
        try {
            String line;
            while (!disposed && (line = localReader.readLine()) != null) {
                processIncomingLine(line);
            }
        } catch (IOException e) {
            problem = String.valueOf(e.getMessage());
        }
        // only react if this is still the current connection (an old reader must not tear down a newer one)
        if (!disposed && this.reader == localReader) {
            logger.debug("Connection to eGate {} lost: {}", config.ipAddress, problem);
            updateStatus(ThingStatusDetail.COMMUNICATION_ERROR, problem);
            scheduleReconnect();
        }
    }

    private void processIncomingLine(String line) {
        if (line.isBlank()) {
            return;
        }
        Map<String, String> params = parseLine(line);
        if (INSTRUCTION_FSSRECEIVE.equals(params.get("Instruction")) || params.containsKey(NAME_FSSRECEIVE)) {
            handleFssReceiveLine(params, line);
        } else {
            logger.trace("Ignoring line from eGate {}: {}", config.ipAddress, line);
        }
    }

    private void handleFssReceiveLine(Map<String, String> params, String rawLine) {
        String id = params.get("ID");
        String commandParam = params.get("Command");
        if (id == null || commandParam == null) {
            logger.debug("Malformed FssReceive line from eGate {}: {}", config.ipAddress, rawLine);
            return;
        }

        int commandValue;
        int value = 0;
        try {
            commandValue = Integer.parseInt(commandParam);
            String valueParam = params.get("Value");
            if (valueParam != null && !valueParam.isBlank()) {
                value = Integer.parseInt(valueParam);
            }
        } catch (NumberFormatException e) {
            logger.debug("Malformed numeric field in FssReceive line from eGate {}: {}", config.ipAddress, rawLine);
            return;
        }

        DominoswissCommand command = DominoswissCommand.fromValue(commandValue);
        if (command == null) {
            logger.debug("Received unknown FssReceive command value {} for id {} from eGate {}", commandValue, id,
                    config.ipAddress);
            return;
        }

        dispatchFssReceive(id, command, value);
    }

    private void dispatchFssReceive(String id, DominoswissCommand command, int value) {
        DominoswissActorHandler handler = registry.get(id);
        if (handler == null) {
            logger.debug("Received FssReceive for id {} (command={}, value={}) which is not registered to any thing",
                    id, command, value);
            return;
        }
        try {
            handler.handleFssReceive(command, value);
        } catch (RuntimeException e) {
            logger.warn("Error dispatching FssReceive (id={}, command={}) to thing {}", id, command,
                    handler.getThingUID(), e);
        }
    }

    /**
     * Parses one semicolon-separated protocol line (e.g. {@code Instruction=2;ID=4;Command=3;
     * Value=0;Priority=0;}) into a key/value map. Bare tokens without an "=" (e.g. the leading
     * instruction name in "instruction by name" notation, like {@code FssReceive;ID=...}) are
     * kept as keys with an empty value, so callers can still detect their presence.
     */
    private static Map<String, String> parseLine(String line) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String token : line.split(";")) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            int idx = trimmed.indexOf('=');
            if (idx > 0) {
                result.put(trimmed.substring(0, idx).trim(), trimmed.substring(idx + 1).trim());
            } else {
                result.put(trimmed, "");
            }
        }
        return result;
    }
}
