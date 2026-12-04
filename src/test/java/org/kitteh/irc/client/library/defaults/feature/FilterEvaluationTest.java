package org.kitteh.irc.client.library.defaults.feature;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.FakeClient;
import org.kitteh.irc.client.library.feature.EventManager;
import org.kitteh.irc.client.library.feature.filter.MultiFilter;
import org.kitteh.irc.lib.mbassador.listener.Filter;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.lib.mbassador.listener.IncludeFilters;
import org.kitteh.irc.lib.mbassador.subscription.SubscriptionContext;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Confirms a custom filter annotation works without registration, including
 * when repeated, and that each filter runs once per handler however many
 * times it is named.
 */
public class FilterEvaluationTest {
    @Filter(CountingProcessor.class)
    @Repeatable(Counted.List.class)
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    public @interface Counted {
        @Retention(RetentionPolicy.RUNTIME)
        @Target(ElementType.METHOD)
        @interface List {
            Counted[] value();
        }

        String value();
    }

    /**
     * Names the same filter as {@link Counted}, through {@link IncludeFilters}.
     */
    @IncludeFilters(@Filter(CountingProcessor.class))
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    public @interface AlsoCounted {
    }

    public static class Event {
        final String name;
        int evaluations;
        boolean received;

        Event(String name) {
            this.name = name;
        }
    }

    public static class SingleEvent extends Event {
        SingleEvent(String name) {
            super(name);
        }
    }

    public static class RepeatedEvent extends Event {
        RepeatedEvent(String name) {
            super(name);
        }
    }

    public static class NamedTwiceEvent extends Event {
        NamedTwiceEvent(String name) {
            super(name);
        }
    }

    public static class CountingProcessor implements MultiFilter<Event, Counted> {
        @Override
        public boolean accepts(@NonNull Event event, @NonNull Counted counted) {
            return counted.value().equals(event.name);
        }

        @Override
        public @NonNull Class<Counted> getAnnotationType() {
            return Counted.class;
        }

        // Counts each time the bus runs this filter
        @Override
        public boolean accepts(Event event, SubscriptionContext context) {
            event.evaluations++;
            return MultiFilter.super.accepts(event, context);
        }
    }

    public static class Listener {
        @Handler
        @Counted("a")
        public void single(SingleEvent event) {
            event.received = true;
        }

        @Handler
        @Counted("a")
        @Counted("b")
        public void repeated(RepeatedEvent event) {
            event.received = true;
        }

        @Handler(filters = @Filter(CountingProcessor.class))
        @Counted("a")
        @Counted("b")
        @AlsoCounted
        public void namedTwice(NamedTwiceEvent event) {
            event.received = true;
        }
    }

    private static void assertFiltered(EventManager manager, Event event, boolean expectReceived) {
        manager.callEvent(event);
        String description = event.getClass().getSimpleName() + ' ' + event.name;
        Assertions.assertEquals(expectReceived, event.received, description);
        Assertions.assertEquals(1, event.evaluations, description);
    }

    /**
     * Tests each handler's filtering and that the filter runs once per event.
     */
    @Test
    public void testFilteredOnce() {
        EventManager manager = new FakeClient().getEventManager();
        manager.registerEventListener(new Listener());

        assertFiltered(manager, new SingleEvent("a"), true);
        assertFiltered(manager, new SingleEvent("b"), false);

        assertFiltered(manager, new RepeatedEvent("a"), true);
        assertFiltered(manager, new RepeatedEvent("b"), true);
        assertFiltered(manager, new RepeatedEvent("z"), false);

        // Named by @Handler(filters), by @Counted twice (in its container) and by @AlsoCounted's @IncludeFilters
        assertFiltered(manager, new NamedTwiceEvent("b"), true);
        assertFiltered(manager, new NamedTwiceEvent("z"), false);
    }
}
