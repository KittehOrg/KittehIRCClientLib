package org.kitteh.irc.client.library.feature.filter;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.FakeClient;
import org.kitteh.irc.client.library.defaults.element.DefaultActor;
import org.kitteh.irc.client.library.defaults.element.DefaultServerMessage;
import org.kitteh.irc.client.library.defaults.listener.DefaultStandardReplyListener;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.client.FailEvent;
import org.kitteh.irc.client.library.event.client.NoteEvent;
import org.kitteh.irc.client.library.event.client.StandardReplyEvent;
import org.kitteh.irc.client.library.event.client.WarnEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Tests {@link StandardReplyFilter}.
 */
public class StandardReplyFilterTest {
    private static final String LINE = "FAIL PRIVMSG INVALID_UTF8 :Message rejected, your IRC software MUST use UTF-8 encoding on this network";

    private final FakeClient client = new FakeClient();
    private final StandardReplyFilter.Processor processor = new StandardReplyFilter.Processor();

    // Annotation sources for testing the processor directly

    @StandardReplyFilter
    private void blank() {
    }

    @StandardReplyFilter(code = "INVALID_UTF8")
    private void code() {
    }

    @StandardReplyFilter(command = "PRIVMSG")
    private void command() {
    }

    @StandardReplyFilter(type = "FAIL")
    private void type() {
    }

    @StandardReplyFilter(type = "fail", command = "privmsg", code = "invalid_utf8")
    private void lowercase() {
    }

    @StandardReplyFilter(type = "FAIL", command = "PRIVMSG", code = "INVALID_UTF8")
    private void allThree() {
    }

    @StandardReplyFilter(code = "INVALID_UTF8")
    @StandardReplyFilter(code = "NEED_REGISTRATION")
    private void repeated() {
    }

    private StandardReplyFilter[] filters(String method) {
        try {
            return StandardReplyFilterTest.class.getDeclaredMethod(method).getAnnotationsByType(StandardReplyFilter.class);
        } catch (NoSuchMethodException e) {
            throw new AssertionError(e);
        }
    }

    private boolean accepts(String method, StandardReplyEvent event) {
        StandardReplyFilter[] filters = this.filters(method);
        Assertions.assertTrue(filters.length > 0, "No annotations on " + method);
        for (StandardReplyFilter filter : filters) {
            if (this.processor.accepts(event, filter)) {
                return true;
            }
        }
        return false;
    }

    private StandardReplyEvent event(StandardReplyEvent.Type type, String command, String code) {
        DefaultServerMessage message = new DefaultServerMessage.StringCommand(type.name(), type.name() + ' ' + command + ' ' + code + " :description", Collections.emptyList());
        return switch (type) {
            case FAIL -> new FailEvent(this.client, message, command, code, Collections.emptyList(), "description");
            case WARN -> new WarnEvent(this.client, message, command, code, Collections.emptyList(), "description");
            case NOTE -> new NoteEvent(this.client, message, command, code, Collections.emptyList(), "description");
        };
    }

    /**
     * A filter with every value blank matches everything.
     */
    @Test
    public void blankMatchesAny() {
        for (StandardReplyEvent.Type type : StandardReplyEvent.Type.values()) {
            Assertions.assertTrue(this.accepts("blank", this.event(type, "PRIVMSG", "INVALID_UTF8")));
            Assertions.assertTrue(this.accepts("blank", this.event(type, "*", "ACCOUNT_REQUIRED")));
        }
    }

    /**
     * Each value matches on its own, with the others blank.
     */
    @Test
    public void singleValues() {
        Assertions.assertTrue(this.accepts("code", this.event(StandardReplyEvent.Type.FAIL, "PRIVMSG", "INVALID_UTF8")));
        Assertions.assertTrue(this.accepts("code", this.event(StandardReplyEvent.Type.WARN, "TOPIC", "INVALID_UTF8")));
        Assertions.assertFalse(this.accepts("code", this.event(StandardReplyEvent.Type.FAIL, "PRIVMSG", "INVALID_UTF")));

        Assertions.assertTrue(this.accepts("command", this.event(StandardReplyEvent.Type.NOTE, "PRIVMSG", "ANYTHING")));
        Assertions.assertFalse(this.accepts("command", this.event(StandardReplyEvent.Type.FAIL, "NOTICE", "INVALID_UTF8")));

        Assertions.assertTrue(this.accepts("type", this.event(StandardReplyEvent.Type.FAIL, "*", "ANYTHING")));
        Assertions.assertFalse(this.accepts("type", this.event(StandardReplyEvent.Type.WARN, "PRIVMSG", "INVALID_UTF8")));
        Assertions.assertFalse(this.accepts("type", this.event(StandardReplyEvent.Type.NOTE, "PRIVMSG", "INVALID_UTF8")));
    }

    /**
     * Values are compared case-insensitively.
     */
    @Test
    public void caseInsensitive() {
        Assertions.assertTrue(this.accepts("lowercase", this.event(StandardReplyEvent.Type.FAIL, "PRIVMSG", "INVALID_UTF8")));
        Assertions.assertTrue(this.accepts("code", this.event(StandardReplyEvent.Type.FAIL, "privmsg", "invalid_utf8")));
    }

    /**
     * All values in one annotation must match.
     */
    @Test
    public void allValuesInOneAnnotation() {
        Assertions.assertTrue(this.accepts("allThree", this.event(StandardReplyEvent.Type.FAIL, "PRIVMSG", "INVALID_UTF8")));
        Assertions.assertFalse(this.accepts("allThree", this.event(StandardReplyEvent.Type.WARN, "PRIVMSG", "INVALID_UTF8")));
        Assertions.assertFalse(this.accepts("allThree", this.event(StandardReplyEvent.Type.FAIL, "TOPIC", "INVALID_UTF8")));
        Assertions.assertFalse(this.accepts("allThree", this.event(StandardReplyEvent.Type.FAIL, "PRIVMSG", "OTHER")));
    }

    /**
     * Repeated annotations match if any one of them does.
     */
    @Test
    public void repeatedAnnotations() {
        Assertions.assertEquals(2, this.filters("repeated").length);
        Assertions.assertTrue(this.accepts("repeated", this.event(StandardReplyEvent.Type.FAIL, "PRIVMSG", "INVALID_UTF8")));
        Assertions.assertTrue(this.accepts("repeated", this.event(StandardReplyEvent.Type.FAIL, "JOIN", "NEED_REGISTRATION")));
        Assertions.assertFalse(this.accepts("repeated", this.event(StandardReplyEvent.Type.FAIL, "PRIVMSG", "OTHER")));
    }

    public static class RepeatedListener {
        final List<String> hits = new CopyOnWriteArrayList<>();

        @Handler
        @StandardReplyFilter(code = "ACCOUNT_REQUIRED")
        @StandardReplyFilter(code = StandardReplyEvent.Fails._INVALID_UTF8)
        public void repeated(FailEvent event) {
            this.hits.add(event.getCode());
        }
    }

    /**
     * Repeated annotations filter through the event manager without any registration.
     */
    @Test
    public void repeatedThroughEventManager() {
        RepeatedListener listener = new RepeatedListener();
        this.client.getEventManager().registerEventListener(new DefaultStandardReplyListener(this.client));
        this.client.getEventManager().registerEventListener(listener);

        this.client.getEventManager().callEvent(this.receive(LINE));
        this.client.getEventManager().callEvent(this.receive("FAIL JOIN ACCOUNT_REQUIRED :Log in first"));
        this.client.getEventManager().callEvent(this.receive("FAIL JOIN CHANNEL_FULL :Full"));
        Assertions.assertEquals(List.of("ACCOUNT_REQUIRED", "INVALID_UTF8"), listener.hits.stream().sorted().toList());
    }

    public static class Listener {
        final List<String> hits = new CopyOnWriteArrayList<>();

        @Handler
        @StandardReplyFilter(code = StandardReplyEvent.Fails._INVALID_UTF8)
        public void invalidUtf8(FailEvent event) {
            this.hits.add("invalidUtf8 " + event.getCommand() + ' ' + event.getDescription());
        }

        @Handler
        @StandardReplyFilter(code = "ACCOUNT_REQUIRED")
        public void otherCode(FailEvent event) {
            this.hits.add("otherCode");
        }

        @Handler
        @StandardReplyFilter(type = "WARN", code = StandardReplyEvent.Warns._INVALID_UTF8)
        public void warnOnly(StandardReplyEvent event) {
            this.hits.add("warnOnly");
        }

        @Handler
        @StandardReplyFilter(code = StandardReplyEvent.Fails._INVALID_UTF8)
        public void anyType(StandardReplyEvent event) {
            this.hits.add("anyType " + event.getType());
        }
    }

    private ClientReceiveCommandEvent receive(String line) {
        String[] split = line.split(" :", 2);
        String[] words = split[0].split(" ");
        List<String> parameters = new ArrayList<>(List.of(words).subList(1, words.length));
        parameters.add(split[1]);
        return new ClientReceiveCommandEvent(this.client, new DefaultServerMessage.StringCommand(words[0], line, Collections.emptyList()),
                new DefaultActor(this.client, ""), words[0], parameters);
    }

    /**
     * A received FAIL line, through the default listener and event manager,
     * reaches only the handlers whose filters match.
     */
    @Test
    public void throughEventManager() {
        Listener listener = new Listener();
        this.client.getEventManager().registerEventListener(new DefaultStandardReplyListener(this.client));
        this.client.getEventManager().registerEventListener(listener);

        this.client.getEventManager().callEvent(this.receive(LINE));
        Assertions.assertEquals(List.of("anyType FAIL", "invalidUtf8 PRIVMSG Message rejected, your IRC software MUST use UTF-8 encoding on this network").stream().sorted().toList(),
                listener.hits.stream().sorted().toList());

        listener.hits.clear();
        this.client.getEventManager().callEvent(this.receive("WARN TOPIC INVALID_UTF8 :Bad bytes"));
        Assertions.assertEquals(List.of("anyType WARN", "warnOnly"), listener.hits.stream().sorted().toList());

        listener.hits.clear();
        this.client.getEventManager().callEvent(this.receive("NOTE * SOMETHING :Nothing to see"));
        Assertions.assertTrue(listener.hits.isEmpty(), listener.hits.toString());
    }
}
