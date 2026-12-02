package org.kitteh.irc.client.library.defaults;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.client.library.feature.defaultmessage.DefaultMessageType;
import org.kitteh.irc.client.library.feature.network.ClientConnection;
import org.kitteh.irc.client.library.feature.network.NetworkHandler;
import org.kitteh.irc.client.library.feature.network.Resolver;
import org.kitteh.irc.client.library.feature.sending.MessageSendingQueue;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Tests the state left after reconnecting: old channels and users are
 * forgotten, and intended channels are joined again unless auto-join is
 * disabled.
 */
public class ReconnectTest {
    private Client.WithManagement client;
    private final List<String> queued = new CopyOnWriteArrayList<>();
    private volatile boolean alive;
    private volatile CountDownLatch registrationSent;

    private class RecordingQueue implements MessageSendingQueue {
        @Override
        public void beginSending(@NonNull Consumer<String> consumer) {
        }

        @Override
        public boolean contains(@NonNull String message) {
            return ReconnectTest.this.queued.contains(message);
        }

        @Override
        public @NonNull Optional<Consumer<String>> getConsumer() {
            return Optional.empty();
        }

        @Override
        public void pause() {
        }

        @Override
        public void queue(@NonNull String message) {
            ReconnectTest.this.queued.add(message);
        }

        @Override
        public @NonNull Queue<String> shutdown() {
            return new ArrayDeque<>();
        }
    }

    @BeforeEach
    public void setUp() {
        NetworkHandler handler = new NetworkHandler() {
            @Override
            public @NonNull ClientConnection connect(Client.@NonNull WithManagement client) {
                ReconnectTest.this.alive = true;
                CountDownLatch sent = new CountDownLatch(1);
                ReconnectTest.this.registrationSent = sent;
                client.beginMessageSendingImmediate(line -> {
                    if (line.startsWith("NICK ")) { // Sent after USER
                        sent.countDown();
                    }
                }); // Registration is sent, as by a real connection
                return new ClientConnection() {
                    @Override
                    public boolean isAlive() {
                        return ReconnectTest.this.alive;
                    }

                    @Override
                    public void startPing() {
                    }

                    @Override
                    public void shutdown(DefaultMessageType messageType, boolean reconnect) {
                    }

                    @Override
                    public void shutdown(@Nullable String message, boolean reconnect) {
                    }
                };
            }

            @Override
            public @NonNull Resolver getResolver() {
                throw new UnsupportedOperationException();
            }

            @Override
            public void setResolver(@NonNull Resolver resolver) {
            }
        };
        this.client = (Client.WithManagement) Client.builder().nick("Kitteh")
                .management().networkHandler(handler).messageSendingQueueSupplier(c -> new RecordingQueue()).then().build();
    }

    @AfterEach
    public void tearDown() {
        this.client.shutdown();
    }

    public static class Sync {
        private volatile CountDownLatch latch = new CountDownLatch(1);

        @Handler
        public void command(ClientReceiveCommandEvent event) {
            if ("NOTICE".equals(event.getCommand())) {
                this.latch.countDown();
            }
        }
    }

    private void sync(Sync sync) throws InterruptedException {
        sync.latch = new CountDownLatch(1);
        this.client.processLine(":fake.srv NOTICE Kitteh :sync");
        Assertions.assertTrue(sync.latch.await(5, TimeUnit.SECONDS));
    }

    private void dropConnection() throws InterruptedException {
        // The immediate queue sends on its own thread. If USER were still queued, connect()
        // would treat it as retrying a connection that never registered and skip the reset.
        Assertions.assertTrue(this.registrationSent.await(5, TimeUnit.SECONDS));
        this.alive = false;
    }

    @Test
    public void testReconnectClearsTrackingAndRejoins() throws InterruptedException {
        Sync sync = new Sync();
        this.client.getEventManager().registerEventListener(sync);
        this.client.addChannel("#meow");
        this.client.addKeyProtectedChannel("#secret", "purr");
        this.client.connect();
        this.client.processLine(":fake.srv 001 Kitteh :Welcome");
        this.client.processLine(":Kitteh!kitteh@meow.test JOIN #meow");
        this.client.processLine(":Cat!cat@cat.test JOIN #meow");
        this.sync(sync);
        // First connection: JOINs queued by addChannel aren't duplicated by the reset
        Assertions.assertEquals(List.of("JOIN #meow", "JOIN #secret purr"), this.queued.stream().filter(line -> line.startsWith("JOIN")).toList());
        Assertions.assertTrue(this.client.getActorTracker().getTrackedChannel("#meow").isPresent());
        Assertions.assertTrue(this.client.getActorTracker().getTrackedUser("Cat").isPresent());

        // Sent, then the connection drops
        this.queued.clear();
        this.dropConnection();
        this.client.connect();
        this.sync(sync);
        Assertions.assertTrue(this.client.getChannels().isEmpty());
        Assertions.assertTrue(this.client.getActorTracker().getTrackedUser("Cat").isEmpty());
        Assertions.assertEquals(List.of("JOIN #meow", "JOIN #secret purr"), this.queued.stream().filter(line -> line.startsWith("JOIN")).sorted().toList());
    }

    @Test
    public void testReconnectSkipsRemovedChannels() throws InterruptedException {
        Sync sync = new Sync();
        this.client.getEventManager().registerEventListener(sync);
        this.client.addKeyProtectedChannel("#secret", "purr");
        this.client.addChannel("#meow", "#purr");
        this.client.connect();
        this.sync(sync);
        this.client.removeChannel("#purr");
        this.client.removeIntendedChannel("#secret");
        this.client.addChannel("#secret"); // Key no longer needed
        this.queued.clear();
        this.dropConnection();
        this.client.connect();
        this.sync(sync);
        Assertions.assertEquals(List.of("JOIN #meow", "JOIN #secret"), this.queued.stream().filter(line -> line.startsWith("JOIN")).sorted().toList());
    }

    private List<String> queuedJoins() {
        return this.queued.stream().filter(line -> line.startsWith("JOIN")).sorted().toList();
    }

    @Test
    public void testAutoJoinBuilder() {
        Assertions.assertTrue(this.client.isAutoJoinChannels());
        Client client = Client.builder().autoJoinChannels(false).build();
        try {
            Assertions.assertFalse(client.isAutoJoinChannels());
        } finally {
            client.shutdown();
        }
    }

    @Test
    public void testAutoJoinDisabled() throws InterruptedException {
        Sync sync = new Sync();
        this.client.getEventManager().registerEventListener(sync);
        this.client.setAutoJoinChannels(false);
        Assertions.assertFalse(this.client.isAutoJoinChannels());
        this.client.addChannel("#meow");
        this.client.addKeyProtectedChannel("#secret", "purr");
        this.client.connect();
        this.client.processLine(":fake.srv 001 Kitteh :Welcome");
        this.sync(sync);
        // Nothing joined before registration, by addChannel or the reset
        Assertions.assertEquals(List.of(), this.queuedJoins());
        Assertions.assertEquals(Set.of("#meow", "#secret"), this.client.getIntendedChannels());

        // Joined on request, without duplicates
        this.client.joinIntendedChannels();
        this.client.joinIntendedChannels();
        Assertions.assertEquals(List.of("JOIN #meow", "JOIN #secret purr"), this.queuedJoins());

        // Once registration completes, added channels are joined immediately
        this.client.processLine(":fake.srv 004 Kitteh fake.srv fakeircd-1.0 io ov");
        this.sync(sync);
        this.client.addChannel("#purr");
        Assertions.assertEquals(List.of("JOIN #meow", "JOIN #purr", "JOIN #secret purr"), this.queuedJoins());

        // Channels the client is already in are skipped
        this.client.processLine(":Kitteh!kitteh@meow.test JOIN #meow");
        this.sync(sync);
        this.queued.clear();
        this.client.joinIntendedChannels();
        Assertions.assertEquals(List.of("JOIN #purr", "JOIN #secret purr"), this.queuedJoins());

        // Not rejoined after reconnecting
        this.queued.clear();
        this.dropConnection();
        this.client.connect();
        this.sync(sync);
        Assertions.assertEquals(List.of(), this.queuedJoins());

        // Re-enabled, the next reconnect rejoins
        this.client.setAutoJoinChannels(true);
        this.dropConnection();
        this.client.connect();
        this.sync(sync);
        Assertions.assertEquals(List.of("JOIN #meow", "JOIN #purr", "JOIN #secret purr"), this.queuedJoins());
    }
}
