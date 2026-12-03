package org.kitteh.irc.lib.mbassador.dispatch;

import org.kitteh.irc.lib.mbassador.bus.MessagePublication;
import org.kitteh.irc.lib.mbassador.subscription.AbstractSubscriptionContextAware;

/**
 * Synchronizes message handler invocations for all handlers that specify {@link org.kitteh.irc.lib.mbassador.listener.Synchronized Synchronized}
 *
 * @author bennidi
 *         Date: 3/31/13
 */
public class SynchronizedHandlerInvocation extends AbstractSubscriptionContextAware implements IHandlerInvocation<Object,Object>  {

    private final IHandlerInvocation<Object, Object> delegate;

    public SynchronizedHandlerInvocation(IHandlerInvocation<Object, Object> delegate) {
        super(delegate.getContext());
        this.delegate = delegate;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invoke(final Object listener, final Object message, MessagePublication publication){
        synchronized (listener){
            delegate.invoke(listener, message, publication);
        }
    }

}
