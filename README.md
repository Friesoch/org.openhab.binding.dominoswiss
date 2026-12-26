# Dominoswiss Binding

This binding allows the control of rollershutters, using an eGate as gateway and Dominoswiss radio receivers.
The eGate-gateway is connected via ethernet to openHAB and sends its commands via radio to all rollershutters.
It also continuously listens on that same connection and reports telegrams that the eGate receives over radio -
in particular commands sent by a physical handheld transmitter ("Handsender") - back into openHAB.
See <https://www.brelag.com/> for more information.

## Supported Things

- `egate`: Dominoswiss eGate Server. The eGate is the gateway which sends the commands to the connected
  rollershutters and reports telegrams received over radio. The bridge-type ID is `egate`.
- `blind`: represents one rollershutter, that can be controlled via eGate and that reports handheld transmitter
  events for its id. The thing-type ID is `blind`.
- `group`: represents a Dominoswiss group-address that addresses several blinds at once on the RF level. The
  thing-type ID is `group`.

## Discovery

Unfortunately no automatic discovery is possible due to protocol restrictions.
Every rollershutter (or group) must be known by eGate and can be called by its number of storage-place ("id") on the
eGate gateway.

## Handheld Transmitters ("Handsender")

The Dominoswiss protocol addresses a "storage place" (`id`) on the eGate for both directions:

- When openHAB **sends** a command (`FssTransmit`), the eGate transmits it impersonating whichever handheld
  transmitter is learned into that storage place.
- When the eGate **receives** a radio telegram (`FssReceive`) - e.g. because someone physically pressed a button on
  that very same handheld transmitter - it reports it back over the same connection, tagged with that same `id`.

Because of this, no extra configuration step is required to receive handheld transmitter events for a `blind` or
`group` thing: it is the very same `id` that is already configured for sending. Simply make sure the physical
handheld transmitter you want to observe is learned onto the eGate under that `id` (see the eGate's own
"Speicherplätze" menu / "einlernen").

Every `blind` and `group` thing exposes a trigger channel `handheldTransmitterEvent` that fires one of the following
events whenever the eGate reports a telegram for its `id`:

| Event               | Meaning                                    |
| -------------------- | ------------------------------------------- |
| `PULSE_UP`           | Short pulse up ("wippen")                  |
| `PULSE_DOWN`         | Short pulse down ("wippen")                |
| `CONTINUOUS_UP`      | Continuous drive up ("Dauerfahrt")         |
| `CONTINUOUS_DOWN`    | Continuous drive down ("Dauerfahrt")       |
| `STOP`               | Stop                                       |
| `TOGGLE`             | Light receiver toggle                     |

In addition, the existing `shutter` state channel is updated with a rough (approximate, non-absolute) `UP`/`DOWN`
state whenever a `PULSE_UP`/`CONTINUOUS_UP` or `PULSE_DOWN`/`CONTINUOUS_DOWN`/`CONTINUOUS_DOWN2` event is received.
`STOP` (and any other, unmapped command) intentionally leaves the last mirrored state untouched, since Dominoswiss
blinds report no absolute position feedback.

### Groups

A Dominoswiss group-address represents a single handheld transmitter (or virtual sender identity) that, on the RF
level, addresses several individual blinds at once (e.g. a central remote). Model this with a `group` thing:

- `id`: the group's own storage place on the eGate (used for sending, exactly like a `blind`).
- `members`: a comma-separated list of the `id`s of the individual `blind` things that belong to this group.

Whenever the eGate reports a telegram for the group's `id`, the group thing's own `handheldTransmitterEvent` /
`shutter` channels are updated **and** the very same event is additionally applied to every one of its configured
member blinds - exactly as if each of them had been addressed directly.

## Thing Configuration

The bridge "eGate" has one channel "getconfig" which returns the config of this bridge.
The eGate is configured with both an `ipAddress` and a port.

| Property  | Default | Required | Description                                         |
| --------- | ------- | -------- | ---------------------------------------------------- |
| ipAddress | none    | Yes      | The IP or host name of the Dominoswiss eGate Server   |
| port      | 1318    | Yes      | Port interface of the Dominoswiss eGate Server        |

```java
Bridge dominoswiss:egate:myeGate "My eGate Server" @ "Home" [ ipAddress="localhost", port=5700 ]
```

The thing `blind` represents one blind on the eGate. Each blind is represented by an id set on your eGate.

```java
Thing blind officeBlind "Office" @ "1stFloor" [ id="1"]
```

The thing `group` represents a Dominoswiss group-address.

```java
Thing group officeGroup "Office Group" @ "1stFloor" [ id="50", members="1,2,3"]
```

Both the `blind` and the `group` thing have the following channels:

| Channel Type ID           | Item Type     | Kind    | Description                                                                                        |
| -------------------------- | ------------- | ------- | ---------------------------------------------------------------------------------------------------- |
| pulseUp                   | Rollershutter | State   | sends one pulse up.                                                                                 |
| pulseDown                 | Rollershutter | State   | sends one pulse down.                                                                                |
| continuousUp               | Rollershutter | State   | sends a continuous up. Automatically stops as it is fully up.                                       |
| continuousDown             | Rollershutter | State   | sends a continuous down. Automatically stops as it is fully down.                                   |
| stop                       | Rollershutter | State   | stop the current action. Sent immediately.                                                          |
| shutter                    | Rollershutter | State   | handles up/down/stop commands; also mirrors a rough up/down state on handheld transmitter events.    |
| shutterTilt                | Rollershutter | State   | same as shutter, but tilts using pulse-up/pulse-down.                                               |
| tiltUp                     | Rollershutter | State   | sends 3 pulse-up commands (150ms apart) to tilt.                                                     |
| tiltDown                   | Rollershutter | State   | sends 3 pulse-down commands (150ms apart) to tilt.                                                   |
| handheldTransmitterEvent   | -             | Trigger | fires PULSE_UP/PULSE_DOWN/CONTINUOUS_UP/CONTINUOUS_DOWN/STOP/TOGGLE when a handheld transmitter acts. |

## Changes in version 5.3

- New: `group` thing and `handheldTransmitterEvent` trigger channel (receiving of `FssReceive` telegrams).
- New: the `shutter` channel also reflects the approximate state when a handheld transmitter is used.
- Fixed: commands are now matched on the real channel IDs (`continuousUp`, `continuousDown`, `stop` ...), string
  comparisons use `equals`, and the `shutter` command no longer falls through into the tilt handling.
- The eGate connection is now read continuously by a dedicated reader and reconnects automatically after 10 seconds.
- Unchanged: thing types `egate`/`blind`, all existing channel IDs and configuration parameters.

## Full Example

Sample things file:

```java
Bridge dominoswiss:egate:myeGate "My eGate Server" @ "Home" [ ipAddress="localhost", port="5500" ]
{
    Thing blind officeBlind "Office" @ "1stFloor" [ id="1"]
    Thing blind diningRoomBlind "Dining Room" @ "EG" [id="2"]
    Thing blind kitchenBlind "Kitchen" @ "EG" [id="12"]
    Thing group groundFloorGroup "Ground Floor" @ "EG" [id="50", members="2,12"]
}
```

Sample items file:

```java
Rollershutter OfficeBlindShutter "Office blind" <rollershutter>  (g_blinds) { channel="dominoswiss:blind:myeGate:officeBlind:shutter"}
Rollershutter OfficeBlindShutterTilt "Tilt Office" <rollershutter>  (g_blinds_tilt) { channel="dominoswiss:blind:myeGate:officeBlind:shutterTilt"}
```

Sample rule reacting to a handheld transmitter event:

```java
rule "Log handheld transmitter events for the office blind"
when
    Channel "dominoswiss:blind:myeGate:officeBlind:handheldTransmitterEvent" triggered
then
    logInfo("dominoswiss", "Office handheld transmitter event: " + receivedEvent)
end
```

Sample sitemap file

```java
Switch  item=OfficeBlindShutter
Switch  item=OfficeBlindShutterTilt
```

Sample rule file

This example moves the blind of the office up as the sun passed 110 azimuth (so the sun is no longer shining
directly into the office).

```java
rule "OneSide up"
when
    Item Azimuth changed
then
    val azimuth = Math::round((Azimuth.state as DecimalType).intValue)
    if (azimuth == 110)
    {
        OfficeBlindShutter.sendCommand(UP)
    }
end
```
