package org.kitteh.irc.lib.mbassador.dispatch;

import org.kitteh.irc.lib.mbassador.bus.MessagePublication;
import org.kitteh.irc.lib.mbassador.bus.error.PublicationError;
import org.kitteh.irc.lib.mbassador.subscription.AbstractSubscriptionContextAware;
import org.kitteh.irc.lib.mbassador.subscription.SubscriptionContext;

/**
 * This is the base class for handler invocations that already implements all context related methods only leaving the implementation of the actual invocation mechanism to the concrete subclass.
 *
 * @param <HANDLER> The type of the handler
 * @param <MESSAGE> The type of message the handler consumes
 * @author bennidi
 *         Date: 3/29/13
 */
public abstract class HandlerInvocation<HANDLER, MESSAGE> extends AbstractSubscriptionContextAware implements IHandlerInvocation<HANDLER, MESSAGE>{


    public HandlerInvocation(SubscriptionContext context) {
        super(context);
    }

    protected final void handlePublicationError(MessagePublication publication, PublicationError error){
        publication.markError(error);
        getContext().handleError(error);
    }
}
