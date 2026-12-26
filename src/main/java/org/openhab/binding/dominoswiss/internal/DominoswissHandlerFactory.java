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
import org.openhab.core.thing.Thing;
import org.openhab.core.thing.ThingTypeUID;
import org.openhab.core.thing.binding.BaseThingHandlerFactory;
import org.openhab.core.thing.binding.ThingHandler;
import org.osgi.service.component.annotations.Component;

/**
 * The {@link DominoswissHandlerFactory} is responsible for creating things and thing
 * handlers.
 *
 * @author Frieso Aeschbacher - Initial contribution
 */
@NonNullByDefault
@Component(configurationPid = "binding.dominoswiss", service = org.openhab.core.thing.binding.ThingHandlerFactory.class)
public class DominoswissHandlerFactory extends BaseThingHandlerFactory {

    @Override
    public boolean supportsThingType(ThingTypeUID thingTypeUID) {
        return THING_TYPE_EGATE.equals(thingTypeUID) || THING_TYPE_BLIND.equals(thingTypeUID)
                || THING_TYPE_GROUP.equals(thingTypeUID);
    }

    @Override
    protected @Nullable ThingHandler createHandler(Thing thing) {
        ThingTypeUID thingTypeUID = thing.getThingTypeUID();

        if (THING_TYPE_EGATE.equals(thingTypeUID) && thing instanceof Bridge) {
            return new EGateHandler((Bridge) thing);
        }
        if (THING_TYPE_BLIND.equals(thingTypeUID)) {
            return new BlindHandler(thing);
        }
        if (THING_TYPE_GROUP.equals(thingTypeUID)) {
            return new GroupHandler(thing);
        }

        return null;
    }
}
