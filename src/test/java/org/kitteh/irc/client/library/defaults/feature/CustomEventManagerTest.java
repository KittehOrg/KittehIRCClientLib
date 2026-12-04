package org.kitteh.irc.client.library.defaults.feature;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.FakeClient;
import org.kitteh.irc.client.library.defaults.element.DefaultActor;
import org.kitteh.irc.client.library.defaults.element.DefaultServerMessage;
import org.kitteh.irc.client.library.element.Actor;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.lib.mbassador.bus.MBassador;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.client.library.feature.EventManager;
import org.kitteh.irc.client.library.feature.filter.NumericFilter;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A test that ensures filtering works without explicitly registering filters.
 */
public class CustomEventManagerTest {
    private static class StrippedEventManager implements EventManager {
        private final MBassador<Object> bus = new MBassador<>();

        @Override
        public void callEvent(@NonNull Object event) {
            this.bus.publish(event);
        }

        @Override
        public @NonNull Set<Object> getRegisteredEventListeners() {
            return Collections.emptySet();
        }

        @Override
        public void registerEventListener(@NonNull Object listener) {
            this.bus.subscribe(listener);
        }

        @Override
        public void unregisterEventListener(@NonNull Object listener) {
            this.bus.unsubscribe(listener);
        }
    }

    private static final AtomicInteger unfilteredNumericCount = new AtomicInteger();
    private static final AtomicInteger filteredNumericCount = new AtomicInteger();
    private static final AtomicInteger repeatedNumericCount = new AtomicInteger();

    /**
     * Tests filtering.
     */
    @Test
    public void testStrippedDownFiltering() {
        final FakeClient client = new FakeClient();
        final Actor actor = new DefaultActor(client, "test");
        final StrippedEventManager em = new StrippedEventManager();
        em.registerEventListener(this);
        em.callEvent(new ClientReceiveNumericEvent(client, new DefaultServerMessage.NumericCommand(200, "", Collections.emptyList()), actor, "", 200, Collections.emptyList()));
        em.callEvent(new ClientReceiveNumericEvent(client, new DefaultServerMessage.NumericCommand(300, "", Collections.emptyList()), actor, "", 300, Collections.emptyList()));
        em.callEvent(new ClientReceiveNumericEvent(client, new DefaultServerMessage.NumericCommand(400, "", Collections.emptyList()), actor, "", 400, Collections.emptyList()));
        Assertions.assertEquals(3, unfilteredNumericCount.get());
        Assertions.assertEquals(1, filteredNumericCount.get());
        Assertions.assertEquals(2, repeatedNumericCount.get());
    }

    @Handler
    private void unfilteredNumeric(final ClientReceiveNumericEvent event) {
        unfilteredNumericCount.getAndIncrement();
    }

    @Handler
    @NumericFilter(200)
    private void filteredNumeric(final ClientReceiveNumericEvent event) {
        filteredNumericCount.getAndIncrement();
    }

    @Handler
    @NumericFilter(200)
    @NumericFilter(300)
    private void repeatedNumeric(final ClientReceiveNumericEvent event) {
        repeatedNumericCount.getAndIncrement();
    }
}
