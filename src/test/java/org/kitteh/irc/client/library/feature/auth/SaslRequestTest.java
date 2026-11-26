package org.kitteh.irc.client.library.feature.auth;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.defaults.element.DefaultCapabilityState;
import org.kitteh.irc.client.library.element.CapabilityState;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesAcknowledgedEvent;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesNewSupportedEvent;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesSupportedListEvent;
import org.kitteh.irc.client.library.feature.CapabilityManager;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

/**
 * Tests when SASL requests the capability and starts authenticating.
 */
public class SaslRequestTest {
    private Client client;
    private CapabilityManager capabilityManager;
    private SaslPlain sasl;
    private AbstractSaslProtocol.Listener listener;

    @BeforeEach
    public void setUp() {
        this.client = Mockito.mock(Client.class);
        this.capabilityManager = Mockito.mock(CapabilityManager.class);
        Mockito.when(this.capabilityManager.getCapability(Mockito.anyString())).thenReturn(Optional.empty());
        Mockito.when(this.client.getCapabilityManager()).thenReturn(this.capabilityManager);
        this.sasl = new SaslPlain(this.client, "kitteh", "purr");
        this.listener = (AbstractSaslProtocol.Listener) this.sasl.getEventListener();
    }

    private List<CapabilityState> caps(String... caps) {
        return java.util.Arrays.stream(caps).<CapabilityState>map(c -> new DefaultCapabilityState(this.client, c)).toList();
    }

    private void ack(String... caps) {
        this.listener.capAck(new CapabilitiesAcknowledgedEvent(this.client, Mockito.mock(ServerMessage.class), false, this.caps(caps)));
    }

    private void capNew(String... caps) {
        this.listener.capNew(new CapabilitiesNewSupportedEvent(this.client, Mockito.mock(ServerMessage.class), false, this.caps(caps)));
    }

    @Test
    public void testRegistrationFlow() {
        this.listener.capList(new CapabilitiesSupportedListEvent(this.client, List.of(Mockito.mock(ServerMessage.class)), true, this.caps("sasl=PLAIN,EXTERNAL")));
        Mockito.verify(this.client).sendRawLineImmediately("CAP REQ :sasl ");
        this.ack("sasl");
        Mockito.verify(this.client).sendRawLineImmediately("AUTHENTICATE PLAIN");
    }

    @Test
    public void testUnrequestedAckIgnored() {
        this.ack("sasl");
        Mockito.verify(this.client, Mockito.never()).sendRawLineImmediately(Mockito.anyString());
    }

    @Test
    public void testNewIgnoredByDefault() {
        this.capNew("sasl=PLAIN");
        Mockito.verify(this.client, Mockito.never()).sendRawLineImmediately(Mockito.anyString());
    }

    @Test
    public void testNewRequestsWhenEnabled() {
        this.sasl.setReauthenticateOnNew(true);
        this.capNew("sasl=EXTERNAL");
        Mockito.verify(this.client, Mockito.never()).sendRawLineImmediately(Mockito.anyString());
        this.capNew("sasl=PLAIN");
        Mockito.verify(this.client).sendRawLineImmediately("CAP REQ :sasl ");
        this.ack("sasl");
        Mockito.verify(this.client).sendRawLineImmediately("AUTHENTICATE PLAIN");
        // A later, unrelated ACK doesn't start again
        this.ack("sasl");
        Mockito.verify(this.client, Mockito.times(1)).sendRawLineImmediately("AUTHENTICATE PLAIN");
        // Nothing holds up negotiation after registration
        Mockito.verify(this.client, Mockito.never()).sendRawLineImmediately("CAP END");
    }

    @Test
    public void testNewWhenAlreadyEnabled() {
        this.sasl.setReauthenticateOnNew(true);
        Mockito.when(this.capabilityManager.getCapability("sasl")).thenReturn(Optional.of(new DefaultCapabilityState(this.client, "sasl")));
        this.capNew("sasl=PLAIN,EXTERNAL");
        Mockito.verify(this.client, Mockito.never()).sendRawLineImmediately("CAP REQ :sasl ");
        Mockito.verify(this.client).sendRawLineImmediately("AUTHENTICATE PLAIN");
    }
}
