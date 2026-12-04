package org.kitteh.irc.lib.mbassador.bus.config;

import java.io.Serial;

/**
 * Configuration errors represent specific invalid configurations of a feature in a {@link IBusConfiguration}
 * An invalid feature configuration is assumed to render the bus dysfunctional and as such is thrown as an unchecked exception.
 *
 * @author bennidi
 *         Date: 8/29/14
 */
public class ConfigurationError extends RuntimeException{

    @Serial
    private static final long serialVersionUID = 1L;

    private ConfigurationError(String message) {
        super(message);
    }

    public static ConfigurationError missingFeature(Class<? extends Feature> featureType){
        return new ConfigurationError("The expected feature " + featureType +  " was missing. Use addFeature() in IBusConfiguration to add features.");
    }
}
