package org.kitteh.irc.lib.mbassador.bus;

import org.kitteh.irc.lib.mbassador.bus.common.DeadMessage;
import org.kitteh.irc.lib.mbassador.bus.common.PubSubSupport;
import org.kitteh.irc.lib.mbassador.bus.config.ConfigurationError;
import org.kitteh.irc.lib.mbassador.bus.config.Feature;
import org.kitteh.irc.lib.mbassador.bus.config.IBusConfiguration;
import org.kitteh.irc.lib.mbassador.bus.error.IPublicationErrorHandler;
import org.kitteh.irc.lib.mbassador.bus.error.PublicationError;
import org.kitteh.irc.lib.mbassador.subscription.Subscription;
import org.kitteh.irc.lib.mbassador.subscription.SubscriptionManager;

import java.util.*;

import static org.kitteh.irc.lib.mbassador.bus.config.IBusConfiguration.Properties.BUS_ID;
import static org.kitteh.irc.lib.mbassador.bus.config.IBusConfiguration.Properties.PUBLICATION_ERROR_HANDLERS;

/**
 * The base class for all message bus implementations.
 *
 * @param <T> The type of message this bus consumes
 */
public abstract class AbstractPubSubSupport<T> implements PubSubSupport<T> {

    // this handler will receive all errors that occur during message dispatch or message handling
    private final List<IPublicationErrorHandler> errorHandlers = new ArrayList<>();

    private final MessagePublication.Factory publicationFactory;

    private final SubscriptionManager subscriptionManager;

    private final BusRuntime runtime;

    public static final String ERROR_HANDLER_MSG = """
            INFO: No error handler has been configured to handle exceptions during publication.
            Publication error handlers can be added by IBusConfiguration.addPublicationErrorHandler()
            Falling back to console logger.""";

    @SuppressWarnings("this-escape") // BusRuntime only stores the reference
    public AbstractPubSubSupport(IBusConfiguration configuration) {
        //transfer publication error handlers from the config object
        this.errorHandlers.addAll(configuration.getRegisteredPublicationErrorHandlers());
        if (errorHandlers.isEmpty()) {
            errorHandlers.add(new IPublicationErrorHandler.ConsoleLogger());
            System.out.println(ERROR_HANDLER_MSG);
        }
        this.runtime = new BusRuntime(this)
                .add(PUBLICATION_ERROR_HANDLERS, configuration.getRegisteredPublicationErrorHandlers())
                .add(BUS_ID, configuration.getProperty(BUS_ID, UUID.randomUUID().toString()));
        // configure the pub sub feature
        Feature.SyncPubSub pubSubFeature = configuration.getFeature(Feature.SyncPubSub.class);
        if(pubSubFeature == null){
            throw ConfigurationError.missingFeature(Feature.SyncPubSub.class);
        }
        this.subscriptionManager = pubSubFeature.getSubscriptionManagerProvider()
                .createManager(pubSubFeature.getMetadataReader(), pubSubFeature.getSubscriptionFactory(), runtime);
        this.publicationFactory = pubSubFeature.getPublicationFactory();
    }

    protected MessagePublication.Factory getPublicationFactory() {
        return publicationFactory;
    }


    public Collection<IPublicationErrorHandler> getRegisteredErrorHandlers() {
        return Collections.unmodifiableCollection(errorHandlers);
    }

    public boolean unsubscribe(Object listener) {
        return subscriptionManager.unsubscribe(listener);
    }


    public void subscribe(Object listener) {
        subscriptionManager.subscribe(listener);
    }


    @Override
    public BusRuntime getRuntime() {
        return runtime;
    }

    protected MessagePublication createMessagePublication(T message) {
        Collection<Subscription> subscriptions = getSubscriptionsByMessageType(message.getClass());
        if ((subscriptions == null || subscriptions.isEmpty()) && !message.getClass()
                .equals(DeadMessage.class)) {
            // DeadMessage Event
            subscriptions = getSubscriptionsByMessageType(DeadMessage.class);
            return getPublicationFactory().createPublication(runtime, subscriptions, new DeadMessage(message));
        } else {
            return getPublicationFactory().createPublication(runtime, subscriptions, message);
        }
    }

    // obtain the set of subscriptions for the given message type
    // Note: never returns null!
    protected Collection<Subscription> getSubscriptionsByMessageType(Class<?> messageType) {
        return subscriptionManager.getSubscriptionsByMessageType(messageType);
    }


    protected void handlePublicationError(PublicationError error) {
        for (IPublicationErrorHandler errorHandler : errorHandlers) {
            try
            {
                errorHandler.handleError(error);
            }
            catch (Throwable ex)
            {
                ex.printStackTrace();
            }
        }
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "(" + runtime.get(IBusConfiguration.Properties.BUS_ID) + ")";
    }
}
