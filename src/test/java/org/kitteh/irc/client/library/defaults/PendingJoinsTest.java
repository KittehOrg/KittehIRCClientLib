package org.kitteh.irc.client.library.defaults;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.feature.CaseMapping;
import org.kitteh.irc.client.library.feature.ServerInfo;
import org.mockito.Mockito;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Tests pending JOIN tracking.
 */
public class PendingJoinsTest {
    private final AtomicLong now = new AtomicLong(1000);
    private PendingJoins pending;

    @BeforeEach
    public void before() {
        Client client = Mockito.mock(Client.class);
        ServerInfo serverInfo = Mockito.mock(ServerInfo.class);
        Mockito.when(serverInfo.getCaseMapping()).thenReturn(CaseMapping.RFC1459);
        Mockito.when(client.getServerInfo()).thenReturn(serverInfo);
        this.pending = new PendingJoins(client, this.now::get);
    }

    @Test
    public void testResolvedOnce() {
        this.pending.lineSent("JOIN #meow");
        Assertions.assertTrue(this.pending.resolve("#meow"));
        Assertions.assertFalse(this.pending.resolve("#meow"));
    }

    @Test
    public void testCaseInsensitive() {
        this.pending.lineSent("JOIN #Meow[]");
        Assertions.assertTrue(this.pending.resolve("#MEOW{}"));
    }

    @Test
    public void testMultipleChannelsAndKeys() {
        this.pending.lineSent("JOIN #a,#b key1,key2");
        Assertions.assertTrue(this.pending.resolve("#a"));
        Assertions.assertTrue(this.pending.resolve("#b"));
        Assertions.assertFalse(this.pending.resolve("key1"));
    }

    @Test
    public void testTagsAndCommandCase() {
        this.pending.lineSent("@label=abc join :#meow");
        Assertions.assertTrue(this.pending.resolve("#meow"));
    }

    @Test
    public void testIgnoredLines() {
        this.pending.lineSent("JOIN 0");
        this.pending.lineSent("PRIVMSG #meow :JOIN #meow");
        this.pending.lineSent("JOINX #meow");
        this.pending.lineSent("@tagsonly");
        this.pending.lineSent("JOIN ");
        Assertions.assertFalse(this.pending.resolve("0"));
        Assertions.assertFalse(this.pending.resolve("#meow"));
    }

    @Test
    public void testNeverSent() {
        Assertions.assertFalse(this.pending.resolve("#meow"));
    }

    @Test
    public void testTimeout() {
        this.pending.lineSent("JOIN #meow,#purr");
        this.now.addAndGet(PendingJoins.TIMEOUT_NANOS);
        Assertions.assertTrue(this.pending.resolve("#meow"));
        this.now.addAndGet(1);
        Assertions.assertFalse(this.pending.resolve("#purr"));
    }

    @Test
    public void testResend() {
        this.pending.lineSent("JOIN #meow");
        this.now.addAndGet(TimeUnit.SECONDS.toNanos(40));
        this.pending.lineSent("JOIN #meow");
        Assertions.assertTrue(this.pending.resolve("#meow"));
    }

    @Test
    public void testClear() {
        this.pending.lineSent("JOIN #meow");
        this.pending.clear();
        Assertions.assertFalse(this.pending.resolve("#meow"));
    }
}
