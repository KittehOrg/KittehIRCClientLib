package org.kitteh.irc.lib.mbassador.subscription;

import org.kitteh.irc.lib.mbassador.bus.BusRuntime;
import org.kitteh.irc.lib.mbassador.listener.MetadataReader;

public class SubscriptionManagerProvider implements ISubscriptionManagerProvider {
	/**
	 * Constructs a subscription manager provider.
	 */
	public SubscriptionManagerProvider() {
	}

	@Override
	public SubscriptionManager createManager(MetadataReader reader,
			SubscriptionFactory factory, BusRuntime runtime) {
		return new SubscriptionManager(reader, factory, runtime);
	}
}
