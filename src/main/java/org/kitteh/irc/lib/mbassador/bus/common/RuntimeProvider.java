package org.kitteh.irc.lib.mbassador.bus.common;

import org.kitteh.irc.lib.mbassador.bus.BusRuntime;

/**
 * Each message bus provides a runtime object to access its dynamic features and runtime configuration.
 */
public interface RuntimeProvider {

    BusRuntime getRuntime();
}
