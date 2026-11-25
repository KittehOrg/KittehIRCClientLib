package org.kitteh.irc.client.library.defaults.listener;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.defaults.element.DefaultServerMessage;
import org.kitteh.irc.client.library.defaults.feature.DefaultActorTracker;
import org.kitteh.irc.client.library.defaults.feature.DefaultCapabilityManager;
import org.kitteh.irc.client.library.element.CapabilityState;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.event.abstractbase.ServerMultipleMessageEventBase;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesListEvent;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesSupportedListEvent;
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
    private final List<Object> events = new ArrayList<>();

    @BeforeEach
    public void before() {
        this.client = Mockito.mock(Client.WithManagement.class);
        this.newConnection();
        EventManager eventManager = Mockito.mock(EventManager.class);
        Mockito.doAnswer(invocation -> {
            this.events.add(invocation.getArgument(0));
            return null;
        }).when(eventManager).callEvent(Mockito.any());
        Mockito.when(this.client.getEventManager()).thenReturn(eventManager);
        this.capabilityManager = new DefaultCapabilityManager(this.client);
        Mockito.when(this.client.getCapabilityManager()).thenReturn(this.capabilityManager);
        this.actorTracker = new DefaultActorTracker(this.client);
        this.listener = new DefaultCapListener(this.client);
    }

    private void newConnection() {
        ServerInfo.WithManagement serverInfo = Mockito.mock(ServerInfo.WithManagement.class);
        Mockito.when(serverInfo.getCaseMapping()).thenReturn(CaseMapping.ASCII);
        Mockito.when(this.client.getServerInfo()).thenReturn(serverInfo);
    }

    private void cap(String... args) {
        List<String> params = new ArrayList<>();
        params.add("Kitteh");
        params.addAll(List.of(args));
        List<String> lineParams = new ArrayList<>(List.of(args));
        lineParams.set(lineParams.size() - 1, ':' + lineParams.getLast());
        String line = ":irc.network CAP Kitteh " + String.join(" ", lineParams);
        this.listener.cap(new ClientReceiveCommandEvent(this.client, new DefaultServerMessage.StringCommand("CAP", line, new ArrayList<>()), this.actorTracker.getActor("irc.network"), "CAP", params));
    }

    private List<String> enabled() {
        return this.capabilityManager.getCapabilities().stream().map(CapabilityState::getName).sorted().toList();
    }

    private <T> List<T> events(Class<T> clazz) {
        return this.events.stream().filter(clazz::isInstance).map(clazz::cast).toList();
    }

    private static List<String> lines(ServerMultipleMessageEventBase event) {
        return event.getSource().stream().map(ServerMessage::getMessage).toList();
    }

    @Test
    public void testLsSourceMessagesDoNotAccumulate() {
        this.cap("LS", "away-notify foo");
        this.cap("LS", "*", "multi-prefix");
        this.cap("LS", "bar");
        List<CapabilitiesSupportedListEvent> fired = this.events(CapabilitiesSupportedListEvent.class);
        Assertions.assertEquals(2, fired.size());
        Assertions.assertEquals(List.of(":irc.network CAP Kitteh LS :away-notify foo"), lines(fired.get(0)));
        Assertions.assertEquals(List.of(":irc.network CAP Kitteh LS * :multi-prefix", ":irc.network CAP Kitteh LS :bar"), lines(fired.get(1)));
    }

    @Test
    public void testListSourceMessagesDoNotAccumulate() {
        this.cap("LIST", "away-notify");
        this.cap("LIST", "*", "multi-prefix");
        this.cap("LIST", "sasl");
        List<CapabilitiesListEvent> fired = this.events(CapabilitiesListEvent.class);
        Assertions.assertEquals(2, fired.size());
        Assertions.assertEquals(List.of(":irc.network CAP Kitteh LIST :away-notify"), lines(fired.get(0)));
        Assertions.assertEquals(List.of(":irc.network CAP Kitteh LIST * :multi-prefix", ":irc.network CAP Kitteh LIST :sasl"), lines(fired.get(1)));
        Assertions.assertEquals(List.of("multi-prefix", "sasl"), fired.get(1).getCapabilities().stream().map(CapabilityState::getName).toList());
    }

    @Test
    public void testUnfinishedLsDroppedOnNewConnection() {
        this.cap("LS", "*", "away-notify stale-cap");
        this.newConnection();
        this.cap("LS", "multi-prefix");
        List<CapabilitiesSupportedListEvent> fired = this.events(CapabilitiesSupportedListEvent.class);
        Assertions.assertEquals(1, fired.size());
        Assertions.assertEquals(List.of(":irc.network CAP Kitteh LS :multi-prefix"), lines(fired.getFirst()));
        Assertions.assertEquals(List.of("multi-prefix"), fired.getFirst().getSupportedCapabilities().stream().map(CapabilityState::getName).toList());
        Assertions.assertEquals(List.of("multi-prefix"), this.capabilityManager.getSupportedCapabilities().stream().map(CapabilityState::getName).toList());
    }

    @Test
    public void testUnfinishedListDroppedOnNewConnection() {
        this.cap("LIST", "*", "away-notify");
        this.newConnection();
        this.cap("LIST", "multi-prefix");
        List<CapabilitiesListEvent> fired = this.events(CapabilitiesListEvent.class);
        Assertions.assertEquals(1, fired.size());
        Assertions.assertEquals(List.of(":irc.network CAP Kitteh LIST :multi-prefix"), lines(fired.getFirst()));
        Assertions.assertEquals(List.of("multi-prefix"), this.enabled());
    }

    @Test
    public void testNewReplacesExistingSupportedCapability() {
        this.capabilityManager.endNegotiation();
        this.cap("LS", "multi-prefix draft/languages=17,en,~de");
        this.cap("NEW", "draft/languages=1,en account-tag");

        List<CapabilityState> supported = this.capabilityManager.getSupportedCapabilities();
        Assertions.assertEquals(List.of("multi-prefix", "draft/languages", "account-tag"), supported.stream().map(CapabilityState::getName).toList());
        Assertions.assertEquals("1,en", supported.get(1).getValue().orElse(null));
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
