package org.kitteh.irc.lib.mbassador.listener;

import org.kitteh.irc.lib.mbassador.common.ReflectionUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * All instances of any class defining at least one message handler ({@link MessageHandler}) are message listeners. Thus,
 * a message listener is any object capable of receiving messages by means of defined message handlers.
 * There are no restrictions about the number of allowed message handlers in a message listener.
 * <p>
 * A message listener can be configured using the {@link Listener} annotation but is always implicitly configured by
 * the handler definition it contains.
 * <p>
 * This class is an internal representation of a message listener used to encapsulate all relevant objects
 * and data about that message listener, especially all its handlers.
 * There will be only one instance of MessageListener per message listener class and message bus instance.
 *
 * @param <T> The type of the listener
 * @author bennidi
 *         Date: 12/16/12
 */
public class MessageListener<T> {


    public static Predicate<MessageHandler> forMessage(final Class<?> messageType) {
        return target -> target.handlesMessage(messageType);
    }

    private final ArrayList<MessageHandler> handlers = new ArrayList<>();

    private final Class<T> listenerDefinition;

    private final Listener listenerAnnotation;

    public MessageListener(Class<T> listenerDefinition) {
       this.listenerDefinition = listenerDefinition;
       listenerAnnotation = ReflectionUtils.getAnnotation( listenerDefinition, Listener.class );
    }


    public boolean isFromListener(Class<?> listener){
        return listenerDefinition.equals(listener);
    }

    public boolean useStrongReferences(){
        return listenerAnnotation != null && listenerAnnotation.references().equals(References.Strong);
    }

    public MessageListener<T> addHandlers(Collection<? extends MessageHandler> c) {
        handlers.addAll(c);
        return this;
    }

    public boolean addHandler(MessageHandler messageHandler) {
        return handlers.add(messageHandler);
    }

    public MessageHandler[] getHandlers(){
        MessageHandler[] asArray = new MessageHandler[handlers.size()];
        return handlers.toArray(asArray);
    }

    // used by unit tests
    public List<MessageHandler> getHandlers(Predicate<MessageHandler> filter) {
        List<MessageHandler> matching = new ArrayList<>();
        for (MessageHandler handler : handlers) {
            if (filter.test(handler)) {
                matching.add(handler);
            }
        }
        return matching;
    }

    // used by unit tests
    public boolean handles(Class<?> messageType) {
        return !getHandlers(forMessage(messageType)).isEmpty();
    }

    public Class<T> getListerDefinition() {
        return listenerDefinition;
    }
}
