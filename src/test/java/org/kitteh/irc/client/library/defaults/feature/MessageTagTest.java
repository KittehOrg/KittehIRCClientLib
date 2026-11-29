package org.kitteh.irc.client.library.defaults.feature;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.jspecify.annotations.NonNull;
import org.kitteh.irc.client.library.FakeClient;
import org.kitteh.irc.client.library.element.MessageTag;
import org.kitteh.irc.client.library.feature.MessageTagManager;
import org.kitteh.irc.client.library.util.Listener;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

/**
 * Test out message tag processing
 */
public class MessageTagTest {
    /**
     * Tests a multi-tag environment.
     */
    @Test
    public void multiTag() {
        List<MessageTag> tags = new FakeClient().getMessageTagManager().getCapabilityTags("aaa=bbb;ccc;example.com/ddd=eee");
        Assertions.assertEquals(3, tags.size(), "Failed to process multiple tags");
        Assertions.assertEquals("aaa", tags.get(0).getName(), "Failed to process valid tag name");
        Assertions.assertEquals("bbb", tags.get(0).getValue().orElse(null), "Failed to process valid tag value");
        Assertions.assertEquals("ccc", tags.get(1).getName(), "Failed to process valid tag name");
        Assertions.assertTrue(tags.get(1).getValue().isEmpty(), "Failed to process lack of tag value");
        Assertions.assertEquals("example.com/ddd", tags.get(2).getName(), "Failed to process valid tag name");
        Assertions.assertEquals("eee", tags.get(2).getValue().orElse(null), "Failed to process valid tag value");
    }

    /**
     * Tests unescaping of tag values.
     */
    @Test
    public void escapedValues() {
        List<MessageTag> tags = new FakeClient().getMessageTagManager().getCapabilityTags("a=x\\ny\\rz;b=c\\d;c=e\\;d=f\\:g\\sh\\\\i;e=\\\\n");
        Assertions.assertEquals(5, tags.size(), "Failed to process escaped tags");
        Assertions.assertEquals("x\ny\rz", tags.get(0).getValue().orElse(null), "Failed to unescape CR/LF");
        Assertions.assertEquals("cd", tags.get(1).getValue().orElse(null), "Failed to drop backslash of invalid escape");
        Assertions.assertEquals("e", tags.get(2).getValue().orElse(null), "Failed to drop trailing backslash");
        Assertions.assertEquals("f;g h\\i", tags.get(3).getValue().orElse(null), "Failed to unescape semicolon/space/backslash");
        Assertions.assertEquals("\\n", tags.get(4).getValue().orElse(null), "Failed to unescape backslash before n");
    }

    /**
     * Tests the escaping example from the IRCv3 message tags spec, and empty values.
     */
    @Test
    public void specExampleAndEmptyValues() {
        List<MessageTag> tags = new FakeClient().getMessageTagManager().getCapabilityTags("+example=raw+:=,escaped\\:\\s\\\\;a=;b=\\");
        Assertions.assertEquals(3, tags.size(), "Failed to process tags");
        Assertions.assertEquals("raw+:=,escaped; \\", tags.get(0).getValue().orElse(null), "Failed to unescape spec example");
        Assertions.assertTrue(tags.get(1).getValue().isEmpty(), "Failed to treat empty value as missing");
        Assertions.assertTrue(tags.get(2).getValue().isEmpty(), "Failed to treat value unescaping to empty as missing");
    }

    /**
     * Tests tag name validation for outgoing tags.
     */
    @Test
    public void validNames() {
        for (String name : new String[]{"msgid", "a", "-", "+typing", "+draft/reply", "example.com/foo-bar", "+xn--e1afmkfd.org/foo", "a.b-c/D9"}) {
            Assertions.assertTrue(MessageTag.isValidName(name), "Should accept name: " + name);
        }
        for (String name : new String[]{"", "+", "++a", "my tag", "a;b", "a=b", "a_b", "a/", "/a", "+/a", "a/b/c", "a/b.c", "é"}) {
            Assertions.assertFalse(MessageTag.isValidName(name), "Should reject name: " + name);
        }
    }

    /**
     * Tests that entries without a key are skipped.
     */
    @Test
    public void emptyKeys() {
        List<MessageTag> tags = new FakeClient().getMessageTagManager().getCapabilityTags("a;;=b;c");
        Assertions.assertEquals(2, tags.size(), "Failed to skip entries without a key");
        Assertions.assertEquals("a", tags.get(0).getName());
        Assertions.assertEquals("c", tags.get(1).getName());
    }

    /**
     * Tests that escaping a value and unescaping it gives back the original.
     */
    @Test
    public void escapeRoundTrip() {
        String raw = "a;b c\\d\re\nf\\:g\\s";
        MessageTag outgoing = new MessageTagManager.DefaultMessageTag("+example", raw);
        List<MessageTag> tags = new FakeClient().getMessageTagManager().getCapabilityTags(outgoing.getAsString());
        Assertions.assertEquals(1, tags.size());
        Assertions.assertEquals(raw, tags.getFirst().getValue().orElse(null), "Failed to round-trip escaped value");
    }

    /**
     * Tests that tag keys are case-sensitive, and that the final duplicate wins.
     */
    @Test
    public void caseSensitiveKeys() {
        List<MessageTag> tags = new FakeClient().getMessageTagManager().getCapabilityTags("Key=1;key=2;Key=3");
        Assertions.assertEquals(2, tags.size(), "Failed to keep case-distinct keys");
        Assertions.assertEquals("Key", tags.get(0).getName());
        Assertions.assertEquals("3", tags.get(0).getValue().orElse(null), "Failed to keep final duplicate");
        Assertions.assertEquals("key", tags.get(1).getName());
        Assertions.assertEquals("2", tags.get(1).getValue().orElse(null));
    }

    private static final String TIME = "2012-06-30T23:59:60.419Z";

    /**
     * Tests processing of the time tag.
     */
    @Test
    public void timeTag() {
        List<MessageTag> tags = new FakeClient().getMessageTagManager().getCapabilityTags("time=" + TIME);
        Assertions.assertEquals(1, tags.size(), "Failed to process time tag");
        Assertions.assertInstanceOf(MessageTag.Time.class, tags.getFirst(), "Failed to process time tag as MessageTag.Time");
        Assertions.assertEquals(((MessageTag.Time) tags.getFirst()).getTime(), Instant.parse(TIME), "Failed to process time tag");
    }

    /**
     * Tests the client-only typing tag with each spec value.
     */
    @Test
    public void typingTag() {
        for (MessageTag.Typing.State state : MessageTag.Typing.State.values()) {
            String value = state.name().toLowerCase(Locale.ROOT);
            List<MessageTag> tags = new FakeClient().getMessageTagManager().getCapabilityTags("+typing=" + value);
            Assertions.assertEquals(1, tags.size(), "Failed to process typing tag");
            MessageTag.Typing typing = Assertions.assertInstanceOf(MessageTag.Typing.class, tags.getFirst(), "Failed to process +typing=" + value + " as MessageTag.Typing");
            Assertions.assertEquals("+typing", typing.getName());
            Assertions.assertEquals(value, typing.getValue().orElse(null));
            Assertions.assertEquals(state, typing.getState(), "Wrong state for +typing=" + value);
        }
    }

    /**
     * Tests that a typing tag with a missing or unknown value is left as a
     * plain tag, without reporting an exception, and that the unprefixed
     * name isn't treated as the typing tag.
     */
    @Test
    public void typingTagInvalid() {
        @SuppressWarnings("unchecked")
        Listener<Exception> exceptions = Mockito.mock(Listener.class);
        FakeClient client = new FakeClient() {
            @Override
            public @NonNull Listener<Exception> getExceptionListener() {
                return exceptions;
            }
        };
        for (String tag : new String[]{"+typing", "+typing=", "+typing=bogus", "+typing=activ", "typing=active"}) {
            List<MessageTag> tags = client.getMessageTagManager().getCapabilityTags(tag);
            Assertions.assertEquals(1, tags.size(), "Failed to process " + tag);
            Assertions.assertFalse(tags.getFirst() instanceof MessageTag.Typing, "Should not be MessageTag.Typing: " + tag);
        }
        Mockito.verify(exceptions, Mockito.never()).queue(ArgumentMatchers.any());
    }

    /**
     * Tests that typing values are matched regardless of the default locale.
     */
    @Test
    public void typingTagLocale() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            for (String value : new String[]{"active", "ACTIVE"}) {
                List<MessageTag> tags = new FakeClient().getMessageTagManager().getCapabilityTags("+typing=" + value);
                MessageTag.Typing typing = Assertions.assertInstanceOf(MessageTag.Typing.class, tags.getFirst(), "Failed under Turkish locale: " + value);
                Assertions.assertEquals(MessageTag.Typing.State.ACTIVE, typing.getState());
            }
        } finally {
            Locale.setDefault(original);
        }
    }
}
