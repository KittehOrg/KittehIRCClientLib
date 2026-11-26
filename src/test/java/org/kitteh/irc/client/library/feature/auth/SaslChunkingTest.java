package org.kitteh.irc.client.library.feature.auth;

import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.mockito.InOrder;
import org.mockito.Mockito;

/**
 * Tests AUTHENTICATE responses are split into 400 byte chunks.
 */
public class SaslChunkingTest {
    private static String repeat(char c, int count) {
        return String.valueOf(c).repeat(count);
    }

    @Test
    public void testEmpty() {
        Client client = Mockito.mock(Client.class);
        new SaslExternal(client).sendAuthenticateResponse("");
        Mockito.verify(client).sendRawLineImmediately("AUTHENTICATE +");
    }

    @Test
    public void testShort() {
        Client client = Mockito.mock(Client.class);
        new SaslExternal(client).sendAuthenticateResponse("abcd");
        Mockito.verify(client).sendRawLineImmediately("AUTHENTICATE abcd");
        Mockito.verifyNoMoreInteractions(client);
    }

    @Test
    public void testExactly400() {
        Client client = Mockito.mock(Client.class);
        new SaslExternal(client).sendAuthenticateResponse(repeat('a', 400));
        InOrder order = Mockito.inOrder(client);
        order.verify(client).sendRawLineImmediately("AUTHENTICATE " + repeat('a', 400));
        order.verify(client).sendRawLineImmediately("AUTHENTICATE +");
        Mockito.verifyNoMoreInteractions(client);
    }

    @Test
    public void testOver400() {
        Client client = Mockito.mock(Client.class);
        new SaslExternal(client).sendAuthenticateResponse(repeat('a', 400) + repeat('b', 401) + "c");
        InOrder order = Mockito.inOrder(client);
        order.verify(client).sendRawLineImmediately("AUTHENTICATE " + repeat('a', 400));
        order.verify(client).sendRawLineImmediately("AUTHENTICATE " + repeat('b', 400));
        order.verify(client).sendRawLineImmediately("AUTHENTICATE bc");
        Mockito.verifyNoMoreInteractions(client);
    }
}
