package org.kitteh.irc.client.library.defaults;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.defaults.feature.SimpleDefaultMessageMap;
import org.kitteh.irc.client.library.feature.defaultmessage.DefaultMessageType;
import org.mockito.Mockito;

/**
 * Tests the KNOCK lines the client sends.
 */
public class KnockTest {
    private Client client;

    @BeforeEach
    public void setUp() {
        this.client = Mockito.spy(Client.builder().build());
        Mockito.doNothing().when(this.client).sendRawLine(Mockito.anyString());
    }

    @AfterEach
    public void tearDown() {
        this.client.shutdown();
    }

    /**
     * Tests that no message is sent by default.
     */
    @Test
    public void testNoDefaultMessage() {
        this.client.knockChannel("#kitteh");
        Mockito.verify(this.client).sendRawLine("KNOCK #kitteh");
    }

    /**
     * Tests a configured default message, and no message when it's unset.
     */
    @Test
    public void testConfiguredDefaultMessage() {
        this.client.setDefaultMessageMap(new SimpleDefaultMessageMap().setDefault(DefaultMessageType.KNOCK, "let me in"));
        this.client.knockChannel("#kitteh");
        Mockito.verify(this.client).sendRawLine("KNOCK #kitteh :let me in");
        this.client.setDefaultMessageMap(new SimpleDefaultMessageMap().setDefault(DefaultMessageType.KNOCK, null));
        this.client.knockChannel("#kitteh");
        Mockito.verify(this.client).sendRawLine("KNOCK #kitteh");
    }

    /**
     * Tests an explicit message, or none.
     */
    @Test
    public void testExplicitMessage() {
        this.client.knockChannel("#kitteh", "it's cold out here");
        Mockito.verify(this.client).sendRawLine("KNOCK #kitteh :it's cold out here");
        this.client.knockChannel("#meow", null);
        Mockito.verify(this.client).sendRawLine("KNOCK #meow");
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.client.knockChannel("#kitteh", "a\r\nQUIT"));
    }
}
