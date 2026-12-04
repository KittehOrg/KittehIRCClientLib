package org.kitteh.irc.client.library.feature.filter;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.kitteh.irc.client.library.FakeClient;
import org.kitteh.irc.client.library.defaults.element.DefaultActor;
import org.kitteh.irc.client.library.defaults.element.DefaultServerMessage;
import org.kitteh.irc.client.library.element.MessageTag;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.event.client.FailEvent;
import org.kitteh.irc.client.library.event.client.WarnEvent;
import org.kitteh.irc.client.library.event.user.PrivateCtcpQueryEvent;
import org.kitteh.irc.client.library.event.user.PrivateMessageEvent;
import org.kitteh.irc.client.library.feature.MessageTagManager;
import org.kitteh.irc.client.library.util.Listener;
import org.kitteh.irc.lib.mbassador.bus.MBassador;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Tests every KICL filter annotation through the bus, used once, repeated
 * and combined, both through KICL's event manager and through a plain
 * MBassador with no KICL event manager.
 */
public class FilterAnnotationsTest {
    /**
     * A client with a nick and a user, which records anything sent to its
     * exception listener.
     */
    static class TestClient extends FakeClient {
        final List<Exception> exceptions = new CopyOnWriteArrayList<>();
        final User self = user(this);
        private final Listener<Exception> exceptionListener = new Listener<>(this, null) {
            @Override
            public void queue(@NonNull Exception item) {
                TestClient.this.exceptions.add(item);
            }
        };

        @Override
        public @NonNull String getNick() {
            return "Kitteh";
        }

        @Override
        public @NonNull Optional<User> getUser() {
            return Optional.of(this.self);
        }

        @Override
        public @NonNull Listener<Exception> getExceptionListener() {
            return this.exceptionListener;
        }
    }

    static User user(FakeClient client) {
        User user = Mockito.mock(User.class);
        Mockito.when(user.getClient()).thenReturn(client);
        return user;
    }

    /**
     * The two ways a listener can be subscribed.
     */
    enum Bus {
        KICL_EVENT_MANAGER,
        PLAIN_MBASSADOR
    }

    public static class Hits {
        final List<String> hits = new CopyOnWriteArrayList<>();

        void hit(String name) {
            this.hits.add(name);
        }
    }

    public static class FilteredListener extends Hits {
        @Handler
        @CommandFilter("PRIVMSG")
        public void commandSingle(ClientReceiveCommandEvent event) {
            this.hit("commandSingle");
        }

        @Handler
        @CommandFilter("PRIVMSG")
        @CommandFilter("notice")
        public void commandRepeated(ClientReceiveCommandEvent event) {
            this.hit("commandRepeated");
        }

        @Handler
        @NumericFilter(1)
        public void numericSingle(ClientReceiveNumericEvent event) {
            this.hit("numericSingle");
        }

        @Handler
        @NumericFilter(1)
        @NumericFilter(5)
        public void numericRepeated(ClientReceiveNumericEvent event) {
            this.hit("numericRepeated");
        }

        @Handler
        @StandardReplyFilter(code = "INVALID_UTF8")
        public void replySingle(FailEvent event) {
            this.hit("replySingle");
        }

        @Handler
        @StandardReplyFilter(type = "WARN", code = "INVALID_UTF8")
        @StandardReplyFilter(code = "ACCOUNT_REQUIRED")
        public void replyRepeated(org.kitteh.irc.client.library.event.client.StandardReplyEvent event) {
            this.hit("replyRepeated");
        }

        @Handler
        @TagFilter("label")
        public void tagSingle(ClientReceiveCommandEvent event) {
            this.hit("tagSingle");
        }

        @Handler
        @TagFilter("label")
        @TagFilter("msgid")
        public void tagRepeated(ClientReceiveCommandEvent event) {
            this.hit("tagRepeated");
        }

        @Handler
        @CommandFilter("PRIVMSG")
        @TagFilter("label")
        public void commandAndTag(ClientReceiveCommandEvent event) {
            this.hit("commandAndTag");
        }

        @Handler
        @EchoMessage
        public void echo(PrivateMessageEvent event) {
            this.hit("echo");
        }

        @Handler
        @ToSelfOnly
        public void toSelf(PrivateMessageEvent event) {
            this.hit("toSelf");
        }

        @Handler
        @EchoMessage
        @ToSelfOnly
        public void echoAndToSelf(PrivateMessageEvent event) {
            this.hit("echoAndToSelf");
        }

        @Handler
        @MeCommandOnly
        public void me(PrivateCtcpQueryEvent event) {
            this.hit("me");
        }
    }

    private TestClient client;
    private User other;
    private Consumer<Object> publisher;
    private final List<Throwable> busErrors = new ArrayList<>();
    private MBassador<Object> plainBus;

    private FilteredListener subscribe(Bus bus) {
        this.client = new TestClient();
        this.other = user(this.client);
        FilteredListener listener = new FilteredListener();
        if (bus == Bus.KICL_EVENT_MANAGER) {
            this.client.getEventManager().registerEventListener(listener);
            this.publisher = this.client.getEventManager()::callEvent;
        } else {
            this.plainBus = new MBassador<>(error -> this.busErrors.add(error.getCause()));
            this.plainBus.subscribe(listener);
            this.publisher = this.plainBus::publish;
        }
        return listener;
    }

    @AfterEach
    public void noErrors() {
        Assertions.assertEquals(List.of(), this.client.exceptions, "exception listener");
        Assertions.assertEquals(List.of(), this.busErrors, "bus errors");
        if (this.plainBus != null) {
            this.plainBus.shutdown();
        }
    }

    private List<String> fire(FilteredListener listener, Object event) {
        listener.hits.clear();
        this.publisher.accept(event);
        return listener.hits.stream().sorted().toList();
    }

    private ServerMessage message(String command, MessageTag... tags) {
        return new DefaultServerMessage.StringCommand(command, command, List.of(tags));
    }

    private ClientReceiveCommandEvent command(String command, MessageTag... tags) {
        return new ClientReceiveCommandEvent(this.client, this.message(command, tags), new DefaultActor(this.client, "server"), command, List.of());
    }

    private ClientReceiveNumericEvent numeric(int numeric) {
        return new ClientReceiveNumericEvent(this.client, new DefaultServerMessage.NumericCommand(numeric, "", Collections.emptyList()),
                new DefaultActor(this.client, "server"), String.format("%03d", numeric), numeric, Collections.emptyList());
    }

    private static MessageTag tag(String name) {
        return new MessageTagManager.DefaultMessageTag(name, "x");
    }

    @ParameterizedTest
    @EnumSource(Bus.class)
    public void commandFilter(Bus bus) {
        FilteredListener listener = this.subscribe(bus);
        Assertions.assertEquals(List.of("commandRepeated", "commandSingle"), this.fire(listener, this.command("PRIVMSG")));
        Assertions.assertEquals(List.of("commandRepeated"), this.fire(listener, this.command("NOTICE")));
        Assertions.assertEquals(List.of(), this.fire(listener, this.command("JOIN")));
    }

    @ParameterizedTest
    @EnumSource(Bus.class)
    public void numericFilter(Bus bus) {
        FilteredListener listener = this.subscribe(bus);
        Assertions.assertEquals(List.of("numericRepeated", "numericSingle"), this.fire(listener, this.numeric(1)));
        Assertions.assertEquals(List.of("numericRepeated"), this.fire(listener, this.numeric(5)));
        Assertions.assertEquals(List.of(), this.fire(listener, this.numeric(2)));
    }

    @ParameterizedTest
    @EnumSource(Bus.class)
    public void standardReplyFilter(Bus bus) {
        FilteredListener listener = this.subscribe(bus);
        ServerMessage source = this.message("FAIL");
        Assertions.assertEquals(List.of("replySingle"),
                this.fire(listener, new FailEvent(this.client, source, "PRIVMSG", "INVALID_UTF8", List.of(), "d")));
        Assertions.assertEquals(List.of("replyRepeated"),
                this.fire(listener, new WarnEvent(this.client, source, "PRIVMSG", "INVALID_UTF8", List.of(), "d")));
        Assertions.assertEquals(List.of("replyRepeated"),
                this.fire(listener, new FailEvent(this.client, source, "JOIN", "ACCOUNT_REQUIRED", List.of(), "d")));
        Assertions.assertEquals(List.of(),
                this.fire(listener, new FailEvent(this.client, source, "JOIN", "CHANNEL_FULL", List.of(), "d")));
    }

    @ParameterizedTest
    @EnumSource(Bus.class)
    public void tagFilter(Bus bus) {
        FilteredListener listener = this.subscribe(bus);
        Assertions.assertEquals(List.of("tagRepeated", "tagSingle"), this.fire(listener, this.command("JOIN", tag("label"))));
        Assertions.assertEquals(List.of("tagRepeated"), this.fire(listener, this.command("JOIN", tag("msgid"))));
        Assertions.assertEquals(List.of(), this.fire(listener, this.command("JOIN", tag("time"))));
        Assertions.assertEquals(List.of(), this.fire(listener, this.command("JOIN")));
    }

    @ParameterizedTest
    @EnumSource(Bus.class)
    public void differentFiltersMustAllAccept(Bus bus) {
        FilteredListener listener = this.subscribe(bus);
        Assertions.assertTrue(this.fire(listener, this.command("PRIVMSG", tag("label"))).contains("commandAndTag"));
        Assertions.assertFalse(this.fire(listener, this.command("PRIVMSG")).contains("commandAndTag"));
        Assertions.assertFalse(this.fire(listener, this.command("NOTICE", tag("label"))).contains("commandAndTag"));
    }

    @ParameterizedTest
    @EnumSource(Bus.class)
    public void echoMessageAndToSelfOnly(Bus bus) {
        FilteredListener listener = this.subscribe(bus);
        ServerMessage source = this.message("PRIVMSG");
        // From self, to self
        Assertions.assertEquals(List.of("echo", "echoAndToSelf", "toSelf"),
                this.fire(listener, new PrivateMessageEvent(this.client, source, this.client.self, "Kitteh", "hi")));
        // From self, to someone else (case-insensitive nick match is the case mapping's job)
        Assertions.assertEquals(List.of("echo"),
                this.fire(listener, new PrivateMessageEvent(this.client, source, this.client.self, "Someone", "hi")));
        // From someone else, to self
        Assertions.assertEquals(List.of("toSelf"),
                this.fire(listener, new PrivateMessageEvent(this.client, source, this.other, "kitteh", "hi")));
        // From someone else, to someone else
        Assertions.assertEquals(List.of(),
                this.fire(listener, new PrivateMessageEvent(this.client, source, this.other, "Someone", "hi")));
    }

    @ParameterizedTest
    @EnumSource(Bus.class)
    public void meCommandOnly(Bus bus) {
        FilteredListener listener = this.subscribe(bus);
        ServerMessage source = this.message("PRIVMSG");
        Assertions.assertEquals(List.of("me"),
                this.fire(listener, new PrivateCtcpQueryEvent(this.client, source, this.other, "Kitteh", "ACTION waves", null)));
        Assertions.assertEquals(List.of("me"),
                this.fire(listener, new PrivateCtcpQueryEvent(this.client, source, this.other, "Kitteh", "action", null)));
        Assertions.assertEquals(List.of(),
                this.fire(listener, new PrivateCtcpQueryEvent(this.client, source, this.other, "Kitteh", "VERSION", null)));
    }
}
