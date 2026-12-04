package org.kitteh.irc.lib.mbassador.listener;

import org.kitteh.irc.lib.mbassador.common.IPredicate;
import org.kitteh.irc.lib.mbassador.common.ReflectionUtils;
import org.kitteh.irc.lib.mbassador.subscription.MessageEnvelope;

import java.lang.annotation.Annotation;
import java.lang.annotation.Repeatable;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The metadata reader is responsible for parsing and validating message handler configurations.
 *
 * @author bennidi
 *         Date: 11/16/12
 */
public class MetadataReader {

    //  This predicate is used to find all message listeners (methods annotated with @Handler)
    private static final IPredicate<Method> AllMessageHandlers = new IPredicate<Method>() {
        @Override
        public boolean apply(Method target) {
            return ReflectionUtils.getAnnotation(target, Handler.class) != null;
        }
    };

    // cache already created filter instances
    private final Map<Class<? extends IMessageFilter<?>>, IMessageFilter<?>> filterCache = new HashMap<>();

    // retrieve all instances of filters associated with the given subscription
    private IMessageFilter<?>[] getFilter(Method method, Handler subscription) {
        Filter[] filterDefinitions = collectFilters(method, subscription);
        if (filterDefinitions.length == 0) {
            return null;
        }
        IMessageFilter<?>[] filters = new IMessageFilter<?>[filterDefinitions.length];
        int i = 0;
        for (Filter filterDef : filterDefinitions) {
            IMessageFilter<?> filter = filterCache.get(filterDef.value());
            if (filter == null) {
                try {
                    filter = filterDef.value().newInstance();
                    filterCache.put(filterDef.value(), filter);
                } catch (Exception e) {
                    throw new RuntimeException(e);// propagate as runtime exception
                }
            }
            filters[i] = filter;
            i++;
        }
        return filters;
    }

    private Filter[] collectFilters(Method method, Handler subscription) {
        Set<Filter> filters = new LinkedHashSet<>(); // Equal filter annotations name the same filter, keep one of each
        Collections.addAll(filters, subscription.filters());
        for (Class<? extends Annotation> annotationType : getAnnotationTypes(method)) {
            IncludeFilters included = annotationType.getAnnotation(IncludeFilters.class);
            if (included != null) {
                Collections.addAll(filters, included.value());
            }
            Filter filter = annotationType.getAnnotation(Filter.class);
            if (filter != null) {
                filters.add(filter);
            }
        }
        return filters.toArray(new Filter[filters.size()]);
    }

    private static List<Class<? extends Annotation>> getAnnotationTypes(Method method) {
        List<Class<? extends Annotation>> types = new ArrayList<>();
        for (Annotation annotation : method.getAnnotations()) {
            types.add(annotation.annotationType());
            Class<? extends Annotation> repeatedType = getRepeatedType(annotation.annotationType());
            if (repeatedType != null) {
                types.add(repeatedType);
            }
        }
        return types;
    }

    private static Class<? extends Annotation> getRepeatedType(Class<? extends Annotation> containerType) {
        Method value;
        try {
            value = containerType.getDeclaredMethod("value");
        } catch (NoSuchMethodException e) {
            return null;
        }
        Class<?> componentType = value.getReturnType().getComponentType();
        if (componentType == null) {
            return null;
        }
        Repeatable repeatable = componentType.getAnnotation(Repeatable.class);
        if ((repeatable == null) || (repeatable.value() != containerType)) {
            return null;
        }
        return componentType.asSubclass(Annotation.class);
    }

    // get all listeners defined by the given class (includes
    // listeners defined in super classes)
    public <T> MessageListener<T> getMessageListener(Class<T> target) {
        MessageListener<T> listenerMetadata = new MessageListener<>(target);
        // get all handlers (this will include all (inherited) methods directly annotated using @Handler)
        Method[] allHandlers = ReflectionUtils.getMethods(AllMessageHandlers, target);
        final int length = allHandlers.length;

        Method handler;
        for (int i = 0; i < length; i++) {
            handler = allHandlers[i];

            // retain only those that are at the bottom of their respective class hierarchy (deepest overriding method)
            if (!ReflectionUtils.containsOverridingMethod(allHandlers, handler)) {

                // for each handler there will be no overriding method that specifies @Handler annotation
                // but an overriding method does inherit the listener configuration of the overwritten method

                Handler handlerConfig = ReflectionUtils.getAnnotation(handler, Handler.class);
                if (!handlerConfig.enabled() || !isValidMessageHandler(handler)) {
                    continue; // disabled or invalid listeners are ignored
                }
                Method overriddenHandler = ReflectionUtils.getOverridingMethod(handler, target);
                // if a handler is overwritten it inherits the configuration of its parent method
                Map<String, Object> handlerProperties = MessageHandler.Properties.Create(overriddenHandler == null ? handler : overriddenHandler,
                                                                                         handlerConfig,
                                                                                         getFilter(handler, handlerConfig),
                                                                                         listenerMetadata);
                MessageHandler handlerMetadata = new MessageHandler(handlerProperties);
                listenerMetadata.addHandler(handlerMetadata);
            }
        }

        return listenerMetadata;
    }

    private boolean isValidMessageHandler(Method handler) {
        if (handler == null || ReflectionUtils.getAnnotation( handler, Handler.class) == null) {
            return false;
        }
        if (handler.getParameterTypes().length != 1) {
            // a messageHandler only defines one parameter (the message)
            System.out.println("Found no or more than one parameter in messageHandler [" + handler.getName()
                    + "]. A messageHandler must define exactly one parameter");
            return false;
        }
        Enveloped envelope = ReflectionUtils.getAnnotation( handler, Enveloped.class);
        if (envelope != null && !MessageEnvelope.class.isAssignableFrom(handler.getParameterTypes()[0])) {
            System.out.println("Message envelope configured but no subclass of MessageEnvelope found as parameter");
            return false;
        }
        if (envelope != null && envelope.messages().length == 0) {
            System.out.println("Message envelope configured but message types defined for handler");
            return false;
        }
        return true;
    }
}
