package org.kitteh.irc.lib.mbassador.subscription;

import org.kitteh.irc.lib.mbassador.bus.MessagePublication;
import org.kitteh.irc.lib.mbassador.dispatch.IMessageDispatcher;

import java.util.Collection;
import java.util.Comparator;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A subscription is a thread-safe container that manages exactly one message handler of all registered
 * message listeners of the same class, i.e. all subscribed instances (excluding subclasses) of a SingleMessageHandler.class
 * will be referenced in the subscription created for SingleMessageHandler.class.
 * <p>
 * There will be as many unique subscription objects per message listener class as there are message handlers
 * defined in the message listener's class hierarchy.
 * <p>
 * The subscription provides functionality for message publication by means of delegation to the respective
 * message dispatcher.
 */
public class Subscription {

    private final UUID id = UUID.randomUUID();

    protected final Collection<Object> listeners;

    private final IMessageDispatcher dispatcher;

    private final SubscriptionContext context;

    private final CopyOnWriteArrayList<Runnable> onSubscription = new CopyOnWriteArrayList<Runnable>();


    Subscription(SubscriptionContext context, IMessageDispatcher dispatcher, Collection<Object> listeners) {
        this.context = context;
        this.dispatcher = dispatcher;
        this.listeners = listeners;
    }

    /**
     * Check whether this subscription manages a message handler of the given listener class.
     *
     * @param listener The listener class
     * @return true if this subscription manages a handler of the listener class
     */
    public boolean belongsTo(Class<?> listener){
        return context.getHandler().isFromListener(listener);
    }

    /**
     * Check whether this subscription manages the given listener instance.
     *
     * @param listener The listener instance
     * @return true if the listener is subscribed to this subscription
     */
    public boolean contains(Object listener){
        return listeners.contains(listener);
    }

    /**
     * Check whether this subscription manages a specific message type.
     *
     * @param messageType The message type
     * @return true if the handler of this subscription handles the message type
     */
    public boolean handlesMessageType(Class<?> messageType) {
        return context.getHandler().handlesMessage(messageType);
    }

    public Class<?>[] getHandledMessageTypes(){
        return context.getHandler().getHandledMessages();
    }


    public void publish(MessagePublication publication, Object message){
        if(!listeners.isEmpty())
            dispatcher.dispatch(publication, message, listeners);
    }

    public int getPriority() {
        return context.getHandler().getPriority();
    }


    public void subscribe(Object o) {
        listeners.add(o);
        for(Runnable callback : onSubscription.toArray(new Runnable[]{})){
            callback.run();
        }
    }

    public boolean unsubscribe(Object existingListener) {
        return listeners.remove(existingListener);
    }

    public int size() {
        return listeners.size();
    }


    public Handle getHandle(){
        return new Handle();
    }

    public static final Comparator<Subscription> SubscriptionByPriorityDesc = new Comparator<Subscription>() {
        @Override
        public int compare(Subscription o1, Subscription o2) {
            int byPriority = ((Integer)o2.getPriority()).compareTo(o1.getPriority());
            return byPriority == 0 ? o2.id.compareTo(o1.id) : byPriority;
        }
    };


    /**
     * A handle exposes specific functionality of a subscription to be used by clients.
     */
    public class Handle {

        /**
         * Add a runnable that is invoked after a new listener is subscribed to the corresponding subscription.
         * The runnable does not receive any information on the event to prevent clients from introducing coupling
         * between senders/receivers.
         *
         * @param handler The code to be run after each subscription
         */
        void onSubscription(Runnable handler){
            Subscription.this.onSubscription.add(handler);
        }

    }


}
