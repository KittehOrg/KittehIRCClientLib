package org.kitteh.irc.lib.mbassador.dispatch;

import org.kitteh.irc.lib.mbassador.bus.MessagePublication;
import org.kitteh.irc.lib.mbassador.bus.config.IBusConfiguration;
import org.kitteh.irc.lib.mbassador.subscription.AbstractSubscriptionContextAware;

import java.util.concurrent.ExecutorService;

/**
 * This invocation will schedule the wrapped (decorated) invocation to be executed asynchronously
 *
 * @author bennidi
 *         Date: 11/23/12
 */
public class AsynchronousHandlerInvocation extends AbstractSubscriptionContextAware implements IHandlerInvocation<Object, Object> {

    private final IHandlerInvocation<Object, Object> delegate;

    private final ExecutorService executor;

    public AsynchronousHandlerInvocation(IHandlerInvocation<Object, Object> delegate) {
        super(delegate.getContext());
        this.delegate = delegate;
        this.executor = delegate.getContext().getRuntime().get(IBusConfiguration.Properties.AsynchronousHandlerExecutor);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void invoke(final Object listener, final Object message, final MessagePublication publication){
        executor.execute(new Runnable() {
            @Override
            public void run() {
                    delegate.invoke(listener, message, publication);
            }
        });
    }
}
