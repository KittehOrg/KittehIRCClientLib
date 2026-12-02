package org.kitteh.irc.client.library.defaults;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.element.WhoisData;
import org.kitteh.irc.client.library.event.channel.ChannelJoinEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.helper.ActorMessageEvent;
import org.kitteh.irc.client.library.event.user.WhoisEvent;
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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Tests IRCv3 bot-mode: setting the client's own bot mode and tracking
 * other users' bot status.
 */
public class BotModeTest {
    public static class Recorder {
        private final List<WhoisData> whois = new CopyOnWriteArrayList<>();
        private final List<User> joins = new CopyOnWriteArrayList<>();
        private final List<Boolean> fromBot = new CopyOnWriteArrayList<>();
        private volatile CountDownLatch latch = new CountDownLatch(1);

        @Handler
        public void whois(WhoisEvent event) {
            this.whois.add(event.getWhoisData());
        }

        @Handler
        public void join(ChannelJoinEvent event) {
            this.joins.add(event.getUser());
        }

        @Handler
        public void message(ActorMessageEvent<?> event) {
            this.fromBot.add(event.isFromBot());
        }

        @Handler
        public void command(ClientReceiveCommandEvent event) {
            if ("NOTICE".equals(event.getCommand()) && event.getParameters().getLast().equals("sync")) {
                this.latch.countDown();
            }
        }
    }

    // Records lines sent through the normal (non-immediate) queue
    private static class RecordingQueue implements MessageSendingQueue {
        private final List<String> sent;

        RecordingQueue(List<String> sent) {
            this.sent = sent;
        }

        @Override
        public void beginSending(@NonNull Consumer<String> consumer) {
        }

        @Override
        public boolean contains(@NonNull String message) {
            return false;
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
            this.sent.add(message);
        }

        @Override
        public @NonNull Queue<String> shutdown() {
            return new ArrayDeque<>();
        }
    }

    private Client.WithManagement client;
    private final Recorder recorder = new Recorder();
    private final List<String> sent = new CopyOnWriteArrayList<>();

    // Connects to nothing, so negotiation completing can start sending
    private static class StubNetworkHandler implements NetworkHandler {
        @Override
        public @NonNull ClientConnection connect(Client.@NonNull WithManagement client) {
            return new ClientConnection() {
                @Override
                public boolean isAlive() {
                    return true;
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
    }

    private void build(boolean bot) {
        this.client = (Client.WithManagement) Client.builder().nick("Kitteh").bot(bot)
                .management().messageSendingQueueSupplier(c -> new RecordingQueue(this.sent)).networkHandler(new StubNetworkHandler()).then()
                .build();
        this.client.getEventManager().registerEventListener(this.recorder);
        this.client.connect();
    }

    @AfterEach
    public void tearDown() {
        this.client.shutdown();
    }

    private void sync() throws InterruptedException {
        this.client.processLine(":irc.srv NOTICE Kitteh :sync");
        Assertions.assertTrue(this.recorder.latch.await(5, TimeUnit.SECONDS));
        this.recorder.latch = new CountDownLatch(1);
    }

    private void register(boolean botToken) throws InterruptedException {
        this.client.processLine(":irc.srv 001 Kitteh :Welcome");
        this.client.processLine(":irc.srv 004 Kitteh irc.srv ver iowB biklmnopstv");
        this.client.processLine(":irc.srv 005 Kitteh CHANTYPES=# PREFIX=(ov)@+" + (botToken ? " BOT=B" : "") + " :are supported");
        this.client.processLine(":irc.srv 375 Kitteh :MOTD"); // Completes negotiation
        this.sync();
    }

    private List<String> modeLines() {
        return this.sent.stream().filter(line -> line.startsWith("MODE Kitteh")).toList();
    }

    private Optional<Boolean> bot(String nick) {
        return this.client.getActorTracker().getTrackedUser(nick).orElseThrow().isBot();
    }

    @Test
    public void testModeSentAfterRegistration() throws InterruptedException {
        this.build(true);
        this.register(true);
        Assertions.assertEquals(List.of("MODE Kitteh +B"), this.modeLines());
        Assertions.assertFalse(this.client.isBot());

        this.client.processLine(":Kitteh!k@kitteh.test MODE Kitteh +B");
        this.sync();
        Assertions.assertTrue(this.client.isBot());

        // Another 005 with BOT doesn't send it again
        this.client.processLine(":irc.srv 005 Kitteh BOT=B :are supported");
        this.sync();
        Assertions.assertEquals(List.of("MODE Kitteh +B"), this.modeLines());

        // Sent again on the next connection
        this.register(true);
        Assertions.assertEquals(List.of("MODE Kitteh +B", "MODE Kitteh +B"), this.modeLines());
    }

    @Test
    public void testNotRequested() throws InterruptedException {
        this.build(false);
        this.register(true);
        Assertions.assertEquals(List.of(), this.modeLines());
    }

    @Test
    public void testNoTokenThenLater() throws InterruptedException {
        this.build(true);
        this.register(false);
        Assertions.assertEquals(List.of(), this.modeLines());
        Assertions.assertFalse(this.client.isBot());

        this.client.processLine(":irc.srv 005 Kitteh BOT=B :are supported");
        this.sync();
        Assertions.assertEquals(List.of("MODE Kitteh +B"), this.modeLines());
    }

    private void join(boolean botToken) throws InterruptedException {
        this.build(false);
        this.register(botToken);
        this.client.processLine(":Kitteh!k@kitteh.test JOIN #meow");
        this.client.processLine(":Bob!b@bob.test JOIN #meow");
        this.client.processLine(":Ann!a@ann.test JOIN #meow");
        this.sync();
    }

    @Test
    public void testWhoFlags() throws InterruptedException {
        this.join(true);
        Assertions.assertEquals(Optional.empty(), this.bot("Bob"));
        this.client.processLine(":irc.srv 352 Kitteh #meow b bob.test irc.srv Bob HB :0 Bob");
        this.client.processLine(":irc.srv 352 Kitteh #meow a ann.test irc.srv Ann Gr*@ :0 Ann");
        this.client.processLine(":irc.srv 352 Kitteh #meow k kitteh.test irc.srv Kitteh G*@B :0 Kitteh");
        this.client.processLine(":irc.srv 315 Kitteh #meow :End of WHO");
        this.sync();
        Assertions.assertEquals(Optional.of(true), this.bot("Bob"));
        Assertions.assertEquals(Optional.of(false), this.bot("Ann"));
        Assertions.assertEquals(Optional.of(true), this.bot("Kitteh"));
        Assertions.assertEquals(Optional.of(true), this.client.getChannel("#meow").orElseThrow().getUser("Bob").orElseThrow().isBot());

        // A later reply without the flag clears it
        this.client.processLine(":irc.srv 352 Kitteh #meow b bob.test irc.srv Bob H :0 Bob");
        this.client.processLine(":irc.srv 315 Kitteh #meow :End of WHO");
        this.sync();
        Assertions.assertEquals(Optional.of(false), this.bot("Bob"));
    }

    @Test
    public void testWhoXFlags() throws InterruptedException {
        this.join(true);
        this.client.processLine(":irc.srv 354 Kitteh 333 #meow b bob.test irc.srv Bob H@B bob :Bob");
        this.client.processLine(":irc.srv 354 Kitteh 333 #meow a ann.test irc.srv Ann H 0 :Ann");
        this.client.processLine(":irc.srv 315 Kitteh #meow :End of WHO");
        this.sync();
        Assertions.assertEquals(Optional.of(true), this.bot("Bob"));
        Assertions.assertEquals(Optional.of(false), this.bot("Ann"));
    }

    @Test
    public void testWhoFlagsWithoutToken() throws InterruptedException {
        this.join(false);
        this.client.processLine(":irc.srv 352 Kitteh #meow b bob.test irc.srv Bob HB :0 Bob");
        this.client.processLine(":irc.srv 315 Kitteh #meow :End of WHO");
        this.sync();
        Assertions.assertEquals(Optional.empty(), this.bot("Bob"));
    }

    private void whois(String nick, boolean bot) {
        String lower = nick.toLowerCase();
        this.client.processLine(":irc.srv 311 Kitteh " + nick + ' ' + lower.charAt(0) + ' ' + lower + ".test * :" + nick);
        if (bot) {
            this.client.processLine(":irc.srv 335 Kitteh " + nick + " :is a Bot");
        }
        this.client.processLine(":irc.srv 318 Kitteh " + nick + " :End of WHOIS");
    }

    @Test
    public void testWhois() throws InterruptedException {
        this.join(true);
        this.whois("Bob", true);
        this.whois("Ann", false);
        this.whois("Zed", false); // Untracked
        this.sync();
        Assertions.assertEquals(3, this.recorder.whois.size());
        Assertions.assertEquals(Optional.of(true), this.recorder.whois.get(0).isBot());
        Assertions.assertEquals(Optional.of(false), this.recorder.whois.get(1).isBot());
        Assertions.assertEquals(Optional.of(false), this.recorder.whois.get(2).isBot());
        Assertions.assertEquals(Optional.of(true), this.bot("Bob"));
        Assertions.assertEquals(Optional.of(false), this.bot("Ann"));
    }

    @Test
    public void testWhoisWithoutToken() throws InterruptedException {
        this.join(false);
        this.whois("Bob", true);
        this.whois("Ann", false);
        this.sync();
        Assertions.assertEquals(Optional.of(true), this.recorder.whois.get(0).isBot());
        Assertions.assertEquals(Optional.empty(), this.recorder.whois.get(1).isBot());
        Assertions.assertEquals(Optional.of(true), this.bot("Bob"));
        Assertions.assertEquals(Optional.empty(), this.bot("Ann"));
    }

    @Test
    public void testTag() throws InterruptedException {
        this.join(true);

        // Batched (maybe replayed history): ignored
        this.client.processLine("@bot;batch=hist :Bob!b@bob.test PRIVMSG #meow :from the past");
        this.sync();
        Assertions.assertEquals(Optional.empty(), this.bot("Bob"));

        this.client.processLine("@bot :Bob!b@bob.test PRIVMSG #meow :beep");
        this.sync();
        Assertions.assertEquals(Optional.of(true), this.bot("Bob"));

        // A missing tag doesn't clear it
        this.client.processLine(":Bob!b@bob.test PRIVMSG #meow :boop");
        this.sync();
        Assertions.assertEquals(Optional.of(true), this.bot("Bob"));

        // Value is ignored
        this.client.processLine("@bot=future :Ann!a@ann.test PRIVMSG #meow :hi");
        this.sync();
        Assertions.assertEquals(Optional.of(true), this.bot("Ann"));

        // A user tracked by the tagged JOIN itself, with the event's snapshot up to date
        this.client.processLine("@bot :Rob!r@rob.test JOIN #meow");
        this.sync();
        Assertions.assertEquals(Optional.of(true), this.bot("Rob"));
        Assertions.assertEquals(Optional.of(true), this.recorder.joins.getLast().isBot());
    }

    @Test
    public void testIsFromBot() throws InterruptedException {
        this.join(true);
        this.client.processLine(":Bob!b@bob.test PRIVMSG #meow :unknown");
        this.client.processLine("@bot :Zed!z@zed.test PRIVMSG Kitteh :untracked, tagged");
        this.client.processLine("@bot;batch=hist :Ann!a@ann.test NOTICE #meow :batched, tagged");
        this.client.processLine(":Ann!a@ann.test PRIVMSG #meow :still unknown");
        this.client.processLine(":irc.srv 352 Kitteh #meow b bob.test irc.srv Bob HB :0 Bob");
        this.client.processLine(":irc.srv 315 Kitteh #meow :End of WHO");
        this.client.processLine(":Bob!b@bob.test PRIVMSG #meow :tracked bot, no tag");
        this.client.processLine(":Zed!z@zed.test PRIVMSG Kitteh :untracked, no tag");
        this.sync();
        Assertions.assertEquals(List.of(false, true, true, false, true, false), this.recorder.fromBot);
    }
}
