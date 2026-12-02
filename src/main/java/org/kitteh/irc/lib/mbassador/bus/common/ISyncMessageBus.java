package org.kitteh.irc.lib.mbassador.bus.common;

import org.kitteh.irc.lib.mbassador.bus.publication.IPublicationCommand;

/**
 * A message bus that offers synchronous message publication.
 *
 * @param <T> The type of message this bus consumes
 * @param <P> The type of publication command returned by {@link #post(Object)}
 * @author bennidi
 *         Date: 3/29/13
 */
public interface ISyncMessageBus<T, P extends IPublicationCommand> extends PubSubSupport<T>, ErrorHandlingSupport, GenericMessagePublicationSupport<T, P>{


}
