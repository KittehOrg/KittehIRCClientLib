package org.kitteh.irc.lib.mbassador.dispatch;

import org.kitteh.irc.lib.mbassador.bus.MessagePublication;
import org.kitteh.irc.lib.mbassador.subscription.AbstractSubscriptionContextAware;
import org.kitteh.irc.lib.mbassador.subscription.SubscriptionContext;

/**
 * Standard implementation for direct, unfiltered message delivery.
 * <p>
 * For each message delivery, this dispatcher iterates over the listeners
 * and uses the previously provided handler invocation to deliver the message
 * to each listener
 *
 * @author bennidi
 *         Date: 11/23/12
 */
public class MessageDispatcher extends AbstractSubscriptionContextAware implements IMessageDispatcher {

    private final IHandlerInvocation<Object, Object> invocation;

    public MessageDispatcher(SubscriptionContext context, IHandlerInvocation<Object, Object> invocation) {
        super(context);
        this.invocation = invocation;
    }

    @Override
    public void dispatch(final MessagePublication publication, final Object message, final Iterable<?> listeners){
        publication.markDispatched();
        for (Object listener : listeners) {
            getInvocation().invoke(listener, message, publication);
        }
    }

    @Override
    public IHandlerInvocation<Object, Object> getInvocation() {
        return invocation;
    }
}
