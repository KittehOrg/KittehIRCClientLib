package org.kitteh.irc.lib.mbassador.bus.common;

import org.kitteh.irc.lib.mbassador.bus.publication.IPublicationCommand;

/**
 * This interface is meant to be implemented by different bus implementations to offer a consistent way
 * to plug in different methods of message publication.
 * <p>
 * The parametrization of the {@link IPublicationCommand} influences which publication methods (asynchronous,
 * synchronous or conditional etc.) are available.
 *
 * @param <T> The type of message the bus consumes
 * @param <P> The type of publication command returned by {@link #post(Object)}
 */
public interface GenericMessagePublicationSupport<T, P extends IPublicationCommand> extends PubSubSupport<T>, ErrorHandlingSupport{

    /**
     * Publish a message to the bus using one of its supported message publication mechanisms. The supported
     * mechanisms depend on the available implementation and are exposed as subclasses of IPublicationCommand.
     * The standard mechanism is the synchronous dispatch which will publish the message in the current thread
     * and returns after every matching handler has been invoked.
     *
     * @param message Any subtype of T is welcome
     * @return An object that provides access to the available publication methods supported by the message bus.
     */
    P post(T message);

}
