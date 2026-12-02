package org.kitteh.irc.lib.mbassador.subscription;

import org.kitteh.irc.lib.mbassador.bus.BusRuntime;
import org.kitteh.irc.lib.mbassador.listener.MetadataReader;

public interface ISubscriptionManagerProvider {
	SubscriptionManager createManager(MetadataReader reader,
			SubscriptionFactory factory, BusRuntime runtime);
}
