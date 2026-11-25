package org.kitteh.irc.client.library.defaults.listener;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.defaults.element.DefaultServerMessage;
import org.kitteh.irc.client.library.defaults.feature.DefaultActorTracker;
import org.kitteh.irc.client.library.defaults.feature.DefaultCapabilityManager;
import org.kitteh.irc.client.library.element.CapabilityState;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.feature.CaseMapping;
import org.kitteh.irc.client.library.feature.EventManager;
import org.kitteh.irc.client.library.feature.ServerInfo;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

/**
 * Tests the default CAP listener.
 */
public class DefaultCapListenerTest {
    private Client.WithManagement client;
    private DefaultCapListener listener;
    private DefaultActorTracker actorTracker;
    private DefaultCapabilityManager capabilityManager;

    @BeforeEach
    public void before() {
        this.client = Mockito.mock(Client.WithManagement.class);
        ServerInfo.WithManagement serverInfo = Mockito.mock(ServerInfo.WithManagement.class);
        Mockito.when(serverInfo.getCaseMapping()).thenReturn(CaseMapping.ASCII);
        Mockito.when(this.client.getServerInfo()).thenReturn(serverInfo);
        Mockito.when(this.client.getEventManager()).thenReturn(Mockito.mock(EventManager.class));
        this.capabilityManager = new DefaultCapabilityManager(this.client);
        Mockito.when(this.client.getCapabilityManager()).thenReturn(this.capabilityManager);
        this.actorTracker = new DefaultActorTracker(this.client);
        this.listener = new DefaultCapListener(this.client);
    }

    private void cap(String... args) {
        List<String> params = new ArrayList<>();
        params.add("Kitteh");
        params.addAll(List.of(args));
        String line = ":irc.network CAP Kitteh " + String.join(" ", args.length > 1 ? List.of(args[0], ':' + args[1]) : List.of(args));
        this.listener.cap(new ClientReceiveCommandEvent(this.client, new DefaultServerMessage.StringCommand("CAP", line, new ArrayList<>()), this.actorTracker.getActor("irc.network"), "CAP", params));
    }

    private List<String> enabled() {
        return this.capabilityManager.getCapabilities().stream().map(CapabilityState::getName).sorted().toList();
    }

    @Test
    public void testDelDisablesCapability() {
        this.capabilityManager.endNegotiation();
        this.cap("LS", "away-notify sasl=PLAIN multi-prefix");
        this.cap("ACK", "away-notify sasl multi-prefix");
        Assertions.assertEquals(List.of("away-notify", "multi-prefix", "sasl"), this.enabled());

        this.cap("DEL", "away-notify sasl");

        Assertions.assertEquals(List.of("multi-prefix"), this.enabled());
        Assertions.assertEquals(List.of("multi-prefix"), this.capabilityManager.getSupportedCapabilities().stream().map(CapabilityState::getName).toList());
    }

    @Test
    public void testDelOfNotEnabledCapability() {
        this.capabilityManager.endNegotiation();
        this.cap("LS", "away-notify multi-prefix");
        this.cap("ACK", "multi-prefix");

        this.cap("DEL", "away-notify");

        Assertions.assertEquals(List.of("multi-prefix"), this.enabled());
    }
}
