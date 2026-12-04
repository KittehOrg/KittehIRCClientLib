package org.kitteh.irc.lib.mbassador.subscription;

import org.kitteh.irc.lib.mbassador.bus.BusRuntime;
import org.kitteh.irc.lib.mbassador.bus.config.IBusConfiguration;
import org.kitteh.irc.lib.mbassador.bus.error.IPublicationErrorHandler;
import org.kitteh.irc.lib.mbassador.bus.error.MessageBusException;
import org.kitteh.irc.lib.mbassador.common.StrongConcurrentSet;
import org.kitteh.irc.lib.mbassador.common.WeakConcurrentSet;
import org.kitteh.irc.lib.mbassador.dispatch.AsynchronousHandlerInvocation;
import org.kitteh.irc.lib.mbassador.dispatch.EnvelopedMessageDispatcher;
import org.kitteh.irc.lib.mbassador.dispatch.FilteredMessageDispatcher;
import org.kitteh.irc.lib.mbassador.dispatch.HandlerInvocation;
import org.kitteh.irc.lib.mbassador.dispatch.IHandlerInvocation;
import org.kitteh.irc.lib.mbassador.dispatch.IMessageDispatcher;
import org.kitteh.irc.lib.mbassador.dispatch.MessageDispatcher;
import org.kitteh.irc.lib.mbassador.dispatch.SynchronizedHandlerInvocation;
import org.kitteh.irc.lib.mbassador.listener.MessageHandler;

import java.lang.reflect.Constructor;
import java.lang.reflect.Modifier;
import java.util.Collection;

/**
 * The subscription factory is used to create an empty subscription for a specific message handler.
 * The message handler's configuration is evaluated and a corresponding subscription is built.
 */
public class SubscriptionFactory {

    /**
     * Constructs a subscription factory.
     */
    public SubscriptionFactory() {
    }

    public Subscription createSubscription(BusRuntime runtime, MessageHandler handlerMetadata) throws MessageBusException{
        try {
            Collection<IPublicationErrorHandler> errorHandlers = runtime.get(IBusConfiguration.Properties.PUBLICATION_ERROR_HANDLERS);
            SubscriptionContext context = new SubscriptionContext(runtime, handlerMetadata, errorHandlers);
            IHandlerInvocation<Object, Object> invocation = buildInvocationForHandler(context);
            IMessageDispatcher dispatcher = buildDispatcher(context, invocation);
            return new Subscription(context, dispatcher, handlerMetadata.useStrongReferences()
                ? new StrongConcurrentSet<>()
                : new WeakConcurrentSet<>());
        } catch (MessageBusException e) {
            throw e;
        } catch (Exception e) {
            throw new MessageBusException(e);
        }
    }

    protected IHandlerInvocation<Object, Object> buildInvocationForHandler(SubscriptionContext context) throws MessageBusException {
        IHandlerInvocation<Object, Object> invocation = createBaseHandlerInvocation(context);
        if(context.getHandler().isSynchronized()){
            invocation = new SynchronizedHandlerInvocation(invocation);
        }
        if (context.getHandler().isAsynchronous()) {
            invocation = new AsynchronousHandlerInvocation(invocation);
        }
        return invocation;
    }

    protected IMessageDispatcher buildDispatcher(SubscriptionContext context, IHandlerInvocation<Object, Object> invocation) {
        IMessageDispatcher dispatcher = new MessageDispatcher(context, invocation);
        if (context.getHandler().isEnveloped()) {
            dispatcher = new EnvelopedMessageDispatcher(dispatcher);
        }
        if (context.getHandler().isFiltered()) {
            dispatcher = new FilteredMessageDispatcher(dispatcher);
        }
        return dispatcher;
    }

    protected IHandlerInvocation<Object, Object> createBaseHandlerInvocation(SubscriptionContext context) throws MessageBusException {
        Class<? extends HandlerInvocation<?, ?>> invocation = context.getHandler().getHandlerInvocation();
        if(invocation.isMemberClass() && !Modifier.isStatic(invocation.getModifiers())){
            throw new MessageBusException("The handler invocation must be top level class or nested STATIC inner class");
        }
        try {
            Constructor<? extends HandlerInvocation<?, ?>> constructor = invocation.getConstructor(SubscriptionContext.class);
            // Invocations are called reflectively with any listener and message, whatever their declared type arguments
            @SuppressWarnings("unchecked")
            IHandlerInvocation<Object, Object> created = (IHandlerInvocation<Object, Object>) constructor.newInstance(context);
            return created;
        } catch (NoSuchMethodException e) {
            throw new MessageBusException("The provided handler invocation did not specify the necessary constructor "
                    + invocation.getSimpleName() + "(SubscriptionContext);", e);
        } catch (Exception e) {
            throw new MessageBusException("Could not instantiate the provided handler invocation "
                    + invocation.getSimpleName(), e);
        }
    }
}
