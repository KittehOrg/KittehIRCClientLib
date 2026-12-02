package org.kitteh.irc.lib.mbassador.bus;

import org.kitteh.irc.lib.mbassador.bus.common.IMessageBus;
import org.kitteh.irc.lib.mbassador.bus.config.BusConfiguration;
import org.kitteh.irc.lib.mbassador.bus.config.Feature;
import org.kitteh.irc.lib.mbassador.bus.config.IBusConfiguration;
import org.kitteh.irc.lib.mbassador.bus.error.IPublicationErrorHandler;
import org.kitteh.irc.lib.mbassador.bus.error.PublicationError;
import org.kitteh.irc.lib.mbassador.bus.publication.SyncAsyncPostCommand;

import java.util.concurrent.TimeUnit;


public class MBassador<T> extends AbstractSyncAsyncMessageBus<T, SyncAsyncPostCommand<T>> implements IMessageBus<T, SyncAsyncPostCommand<T>> {


    /**
     * Default constructor using default setup. super() will also add a default publication error logger
     */
    public MBassador(){
        this(new BusConfiguration()
                .addFeature(Feature.SyncPubSub.Default())
                .addFeature(Feature.AsynchronousHandlerInvocation.Default())
                .addFeature(Feature.AsynchronousMessageDispatch.Default()));
    }

    /**
     * Construct with default settings and specified publication error handler
     *
     * @param errorHandler The handler to be notified of publication errors
     */
    public MBassador(IPublicationErrorHandler errorHandler) {
        super(new BusConfiguration().addFeature(Feature.SyncPubSub.Default())
                                    .addFeature(Feature.AsynchronousHandlerInvocation.Default())
                                    .addFeature(Feature.AsynchronousMessageDispatch.Default())
                                    .addPublicationErrorHandler(errorHandler));
    }

    /**
     * Construct with fully specified configuration
     *
     * @param configuration The configuration of this bus
     */
    public MBassador(IBusConfiguration configuration) {
        super(configuration);
    }

    public IMessagePublication publishAsync(T message) {
        return addAsynchronousPublication(createMessagePublication(message));
    }

    public IMessagePublication publishAsync(T message, long timeout, TimeUnit unit) {
        return addAsynchronousPublication(createMessagePublication(message), timeout, unit);
    }


    /**
     * Synchronously publish a message to all registered listeners (this includes listeners defined for super types).
     * The call blocks until every message handler has processed the message.
     *
     * @param message The message to publish
     * @return The publication of the message
     */
    public IMessagePublication publish(T message) {
        IMessagePublication publication = createMessagePublication(message);
        try {
            publication.execute();
        } catch (Throwable e) {
            handlePublicationError(new PublicationError()
                    .setMessage("Error during publication of message")
                    .setCause(e)
                    .setPublication(publication));
        }
        finally{
            return publication;
        }
    }


    @Override
    public SyncAsyncPostCommand<T> post(T message) {
        return new SyncAsyncPostCommand<T>(this, message);
    }

}
