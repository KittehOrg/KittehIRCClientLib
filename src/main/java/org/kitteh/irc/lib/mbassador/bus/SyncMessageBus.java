package org.kitteh.irc.lib.mbassador.bus;

import org.kitteh.irc.lib.mbassador.bus.common.ErrorHandlingSupport;
import org.kitteh.irc.lib.mbassador.bus.common.GenericMessagePublicationSupport;
import org.kitteh.irc.lib.mbassador.bus.common.PubSubSupport;
import org.kitteh.irc.lib.mbassador.bus.config.BusConfiguration;
import org.kitteh.irc.lib.mbassador.bus.config.Feature;
import org.kitteh.irc.lib.mbassador.bus.config.IBusConfiguration;
import org.kitteh.irc.lib.mbassador.bus.error.IPublicationErrorHandler;
import org.kitteh.irc.lib.mbassador.bus.error.PublicationError;
import org.kitteh.irc.lib.mbassador.bus.publication.IPublicationCommand;

/**
 * A message bus implementation that offers only synchronous message publication. Using this bus
 * will not create any new threads.
 *
 * @param <T> The type of message this bus consumes
 */
public class SyncMessageBus<T> extends AbstractPubSubSupport<T> implements PubSubSupport<T>, ErrorHandlingSupport, GenericMessagePublicationSupport<T,
        SyncMessageBus<T>.SyncPostCommand> {

    /**
     * Default constructor using default setup. super() will also add a default publication error logger
     */
    public SyncMessageBus() {
        super(new BusConfiguration().addFeature(Feature.SyncPubSub.Default()));
    }

    /**
     * Construct with default settings and specified publication error handler
     *
     * @param errorHandler The handler to be notified of publication errors
     */
    public SyncMessageBus(IPublicationErrorHandler errorHandler) {
        super(new BusConfiguration().addFeature(Feature.SyncPubSub.Default()).addPublicationErrorHandler(errorHandler));
    }

    /**
     * Construct with fully specified configuration
     *
     * @param configuration The configuration of this bus
     */
    public SyncMessageBus(IBusConfiguration configuration) {
        super(configuration);
    }

    @Override
    public IMessagePublication publish(T message) {
        IMessagePublication publication = createMessagePublication(message);
        try {
            publication.execute();
        } catch (Throwable e) {
            handlePublicationError(new PublicationError().setMessage("Error during publication of message")
                                                         .setCause(e)
                                                         .setPublication(publication));
        }
        finally{
            return publication;
        }
    }

    @Override
    public SyncPostCommand post(T message) {
        return new SyncPostCommand(message);
    }

    public class SyncPostCommand implements IPublicationCommand {

        private T message;

        public SyncPostCommand(T message) {
            this.message = message;
        }

        @Override
        public IMessagePublication now() {
            return publish(message);
        }
    }
}
