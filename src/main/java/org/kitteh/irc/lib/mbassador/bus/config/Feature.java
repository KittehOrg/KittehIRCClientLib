package org.kitteh.irc.lib.mbassador.bus.config;

import org.kitteh.irc.lib.mbassador.bus.IMessagePublication;
import org.kitteh.irc.lib.mbassador.bus.MessagePublication;
import org.kitteh.irc.lib.mbassador.listener.MetadataReader;
import org.kitteh.irc.lib.mbassador.subscription.ISubscriptionManagerProvider;
import org.kitteh.irc.lib.mbassador.subscription.SubscriptionFactory;
import org.kitteh.irc.lib.mbassador.subscription.SubscriptionManagerProvider;

import java.util.concurrent.*;

/**
 * A feature defines the configuration of a specific functionality of a message bus.
 *
 * @author bennidi
 *         Date: 8/29/14
 */
public interface Feature {


    class SyncPubSub implements Feature{

        /**
         * Constructs an unconfigured feature; see {@link #defaults()}.
         */
        public SyncPubSub() {
        }

        public static SyncPubSub defaults(){
            return new SyncPubSub()
                    .setMetadataReader(new MetadataReader())
                    .setPublicationFactory(new MessagePublication.Factory())
                    .setSubscriptionFactory(new SubscriptionFactory())
                    .setSubscriptionManagerProvider(new SubscriptionManagerProvider());
        }

        private MessagePublication.Factory publicationFactory;
        private MetadataReader metadataReader;
        private SubscriptionFactory subscriptionFactory;
        private ISubscriptionManagerProvider subscriptionManagerProvider;

        public ISubscriptionManagerProvider getSubscriptionManagerProvider() {
            return subscriptionManagerProvider;
        }

        public SyncPubSub setSubscriptionManagerProvider(ISubscriptionManagerProvider subscriptionManagerProvider) {
            this.subscriptionManagerProvider = subscriptionManagerProvider;
            return this;
        }

        public SubscriptionFactory getSubscriptionFactory() {
            return subscriptionFactory;
        }

        public SyncPubSub setSubscriptionFactory(SubscriptionFactory subscriptionFactory) {
            this.subscriptionFactory = subscriptionFactory;
            return this;
        }

        public MetadataReader getMetadataReader() {
            return metadataReader;
        }

        public SyncPubSub setMetadataReader(MetadataReader metadataReader) {
            this.metadataReader = metadataReader;
            return this;
        }

        /**
         * The message publication factory is used to wrap a published message
         * in a {@link MessagePublication} for processing.
         * @return The factory to be used by the bus to create the publications
         */
        public MessagePublication.Factory getPublicationFactory() {
            return publicationFactory;
        }

        public SyncPubSub setPublicationFactory(MessagePublication.Factory publicationFactory) {
            this.publicationFactory = publicationFactory;
            return this;
        }
    }

    class AsynchronousHandlerInvocation implements Feature{

        protected static final ThreadFactory MESSAGE_HANDLER_THREAD_FACTORY = Thread.ofPlatform().daemon().name("AsyncHandler-", 0).factory();

        /**
         * Constructs an unconfigured feature; see {@link #defaults()}.
         */
        public AsynchronousHandlerInvocation() {
        }

        public static AsynchronousHandlerInvocation defaults(){
            int numberOfCores = Runtime.getRuntime().availableProcessors();
            return defaults(numberOfCores, numberOfCores * 2);
        }

        public static AsynchronousHandlerInvocation defaults(int minThreadCount, int maxThreadCount){
            return new AsynchronousHandlerInvocation().setExecutor(new ThreadPoolExecutor(minThreadCount, maxThreadCount, 1,
                    TimeUnit.MINUTES, new LinkedBlockingQueue<>(), MESSAGE_HANDLER_THREAD_FACTORY));
        }

        private ExecutorService executor;

        public ExecutorService getExecutor() {
            return executor;
        }

        public AsynchronousHandlerInvocation setExecutor(ExecutorService executor) {
            this.executor = executor;
            return this;
        }
    }

    class AsynchronousMessageDispatch implements Feature{

        protected static final ThreadFactory MESSAGE_DISPATCH_THREAD_FACTORY = Thread.ofPlatform().daemon().name("Dispatcher-", 0).factory(); // daemon: do not prevent the JVM from exiting

        /**
         * Constructs an unconfigured feature; see {@link #defaults()}.
         */
        public AsynchronousMessageDispatch() {
        }

        public static AsynchronousMessageDispatch defaults(){
            return new AsynchronousMessageDispatch()
                .setNumberOfMessageDispatchers(2)
                .setDispatcherThreadFactory(MESSAGE_DISPATCH_THREAD_FACTORY)
                .setMessageQueue(new LinkedBlockingQueue<>(Integer.MAX_VALUE));
        }


        private int numberOfMessageDispatchers;
        private BlockingQueue<IMessagePublication> messageQueue;
        private ThreadFactory dispatcherThreadFactory;

        public int getNumberOfMessageDispatchers() {
            return numberOfMessageDispatchers;
        }

        public AsynchronousMessageDispatch setNumberOfMessageDispatchers(int numberOfMessageDispatchers) {
            this.numberOfMessageDispatchers = numberOfMessageDispatchers;
            return this;
        }

        public BlockingQueue<IMessagePublication> getMessageQueue() {
            return messageQueue;
        }

        public AsynchronousMessageDispatch setMessageQueue(BlockingQueue<IMessagePublication> pendingMessages) {
            this.messageQueue = pendingMessages;
            return this;
        }

        public ThreadFactory getDispatcherThreadFactory() {
            return dispatcherThreadFactory;
        }

        public AsynchronousMessageDispatch setDispatcherThreadFactory(ThreadFactory dispatcherThreadFactory) {
            this.dispatcherThreadFactory = dispatcherThreadFactory;
            return this;
        }
    }


}
