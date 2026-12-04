package org.kitteh.irc.lib.mbassador.bus;

import org.kitteh.irc.lib.mbassador.bus.common.IMessageBus;
import org.kitteh.irc.lib.mbassador.bus.config.ConfigurationError;
import org.kitteh.irc.lib.mbassador.bus.config.Feature;
import org.kitteh.irc.lib.mbassador.bus.config.IBusConfiguration;
import org.kitteh.irc.lib.mbassador.bus.error.InternalPublicationError;
import org.kitteh.irc.lib.mbassador.bus.publication.ISyncAsyncPublicationCommand;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * The base class for all message bus implementations with support for asynchronous message dispatch
 *
 * @param <T> The type of message this bus consumes
 * @param <P> The publication commands this bus supports depend on P
 */
public abstract class AbstractSyncAsyncMessageBus<T, P extends ISyncAsyncPublicationCommand>
        extends AbstractPubSubSupport<T> implements IMessageBus<T, P> {

    // executor for asynchronous message handlers
    private final ExecutorService executor;

    // dispatcher settings, so the dispatchers can be started on first use
    private final Feature.AsynchronousMessageDispatch dispatchConfiguration;

    // all threads that are available for asynchronous message dispatching and also the lock for starting and stopping them
    private final List<Thread> dispatchers = new ArrayList<>();

    // set once the dispatchers have been started (or the bus is shut down), so later publications skip the lock
    private volatile boolean dispatchersSettled;

    // guarded by dispatchers
    private boolean shutdown;

    // all pending messages scheduled for asynchronous dispatch are queued here
    private final BlockingQueue<IMessagePublication> pendingMessages;

    @SuppressWarnings("this-escape") // The runtime holds this bus, but adding a property to it doesn't call back into the bus
    protected AbstractSyncAsyncMessageBus(IBusConfiguration configuration) {
        super(configuration);

        // configure asynchronous message dispatch
        Feature.AsynchronousMessageDispatch asyncDispatch = configuration.getFeature(Feature.AsynchronousMessageDispatch.class);
        if(asyncDispatch == null){
            throw ConfigurationError.missingFeature(Feature.AsynchronousMessageDispatch.class);
        }
        pendingMessages = asyncDispatch.getMessageQueue();
        dispatchConfiguration = asyncDispatch;

        // configure asynchronous handler invocation
        Feature.AsynchronousHandlerInvocation asyncInvocation = configuration.getFeature(Feature.AsynchronousHandlerInvocation.class);
        if(asyncInvocation == null){
            throw ConfigurationError.missingFeature(Feature.AsynchronousHandlerInvocation.class);
        }
        this.executor = asyncInvocation.getExecutor();
        getRuntime().add(IBusConfiguration.Properties.ASYNCHRONOUS_HANDLER_EXECUTOR, executor);
    }

    // start the dispatch workers on the first asynchronous publication, unless the bus has been shut down
    private void startDispatchers() {
        if (dispatchersSettled) {
            return;
        }
        synchronized (dispatchers) {
            if (dispatchersSettled) {
                return;
            }
            dispatchersSettled = true;
            if (!shutdown) {
                initDispatcherThreads(dispatchConfiguration);
            }
        }
    }

    private void initDispatcherThreads(Feature.AsynchronousMessageDispatch configuration) {
        for (int i = 0; i < configuration.getNumberOfMessageDispatchers(); i++) {
            // each thread will run forever and process incoming
            // message publication requests
            Thread dispatcher = configuration.getDispatcherThreadFactory().newThread(() -> {
                while (true) {
                    IMessagePublication publication = null;
                    try {
                        publication = pendingMessages.take();
                        publication.execute();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return;
                    } catch(Throwable t){
                        handlePublicationError(new InternalPublicationError(t, "Error in asynchronous dispatch",publication));
                    }
                }
            });
            dispatchers.add(dispatcher);
            dispatcher.start();
        }
    }


    // this method queues a message delivery request
    protected IMessagePublication addAsynchronousPublication(MessagePublication publication) {
        startDispatchers();
        try {
            pendingMessages.put(publication);
            return publication.markScheduled();
        } catch (InterruptedException e) {
            handlePublicationError(new InternalPublicationError(e, "Error while adding an asynchronous message publication", publication));
            return publication;
        }
    }

    // this method queues a message delivery request
    protected IMessagePublication addAsynchronousPublication(MessagePublication publication, long timeout, TimeUnit unit) {
        startDispatchers();
        try {
            return pendingMessages.offer(publication, timeout, unit)
                    ? publication.markScheduled()
                    : publication;
        } catch (InterruptedException e) {
            handlePublicationError(new InternalPublicationError(e, "Error while adding an asynchronous message publication", publication));
            return publication;
        }
    }

    @Override
    public void shutdown() {
        synchronized (dispatchers) {
            shutdown = true;
            dispatchersSettled = true;
            for (Thread dispatcher : dispatchers) {
                dispatcher.interrupt();
            }
        }
        if(executor != null) executor.shutdown();
    }

    @Override
    public boolean hasPendingMessages() {
        return !pendingMessages.isEmpty();
    }

}
