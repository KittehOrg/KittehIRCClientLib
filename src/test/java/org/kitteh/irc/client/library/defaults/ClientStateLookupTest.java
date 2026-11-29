package org.kitteh.irc.client.library.defaults;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.FakeClient;
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultModeInfo;
import org.kitteh.irc.client.library.element.mode.ChannelMode;
import org.kitteh.irc.client.library.element.mode.ModeInfo;
import org.kitteh.irc.client.library.feature.ActorTracker;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Tests looking up users and setting mode info tracking through the client.
 */
public class ClientStateLookupTest {
    private Client.WithManagement client;
    private ActorTracker tracker;

    @BeforeEach
    public void setUp() {
        this.client = (Client.WithManagement) Client.builder().nick("Kitteh").build();
        this.tracker = this.client.getActorTracker();
        this.tracker.trackChannel("#meow");
        this.tracker.trackChannelUser("#meow", (User) this.tracker.getActor("Cat!~cat@cat.test"), Set.of());
    }

    @AfterEach
    public void tearDown() {
        this.client.shutdown();
    }

    /**
     * Tests finding a tracked user by nick, and a snapshot's latest version.
     */
    @Test
    public void testGetUser() {
        User cat = this.client.getUser("CAT").orElseThrow();
        Assertions.assertEquals("Cat", cat.getNick());
        Assertions.assertTrue(this.client.getUser("Dog").isEmpty());
        Assertions.assertEquals("Cat", this.client.getUser(cat.getId().orElseThrow()).orElseThrow().getNick());
        // First user this client tracked: equal by value for the same client only
        Assertions.assertEquals(new User.Id(this.client, 1), cat.getId().orElseThrow());
        Assertions.assertEquals(new User.Id(this.client, 1).hashCode(), cat.getId().orElseThrow().hashCode());
        Assertions.assertNotEquals(new User.Id(new FakeClient(), 1), cat.getId().orElseThrow());

        this.tracker.setUserAccount("Cat", "cat");
        Assertions.assertTrue(cat.isStale());
        Assertions.assertEquals("cat", cat.getLatest().orElseThrow().getAccount().orElseThrow());

        this.tracker.trackUserPart("#meow", "Cat");
        Assertions.assertTrue(this.client.getUser("Cat").isEmpty());
        Assertions.assertTrue(cat.getLatest().isEmpty());
    }

    /**
     * Tests mode info tracking updating the channel, and its argument checks.
     */
    @Test
    public void testSetModeInfoTracking() {
        ChannelMode ban = this.client.getServerInfo().getChannelMode('b').orElseThrow();
        Channel channel = this.client.getChannel("#meow").orElseThrow();
        this.client.setModeInfoTracking(channel, ban, true);
        Assertions.assertTrue(channel.isStale());
        Assertions.assertTrue(this.client.getChannel("#meow").orElseThrow().getModeInfoList(ban).orElseThrow().isEmpty());
        this.client.setModeInfoTracking("#MEOW", ban, false);
        Assertions.assertTrue(this.client.getChannel("#meow").orElseThrow().getModeInfoList(ban).isEmpty());

        Assertions.assertThrows(IllegalStateException.class, () -> this.client.setModeInfoTracking("#purr", ban, true));
        ChannelMode secret = this.client.getServerInfo().getChannelMode('s').orElseThrow();
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.client.setModeInfoTracking("#meow", secret, true));
    }

    private void addBan(String mask) {
        ChannelMode ban = this.client.getServerInfo().getChannelMode('b').orElseThrow();
        Channel channel = this.client.getChannel("#meow").orElseThrow();
        this.tracker.trackChannelModeInfo("#meow", true, new DefaultModeInfo(this.client, channel, ban, mask, "op", Instant.now()));
    }

    /**
     * Tests a ban seen after tracking starts, before the list arrives,
     * being added (it used to throw), whether or not a snapshot was built
     * in between.
     */
    @Test
    public void testModeInfoChangeBeforeListArrives() {
        ChannelMode ban = this.client.getServerInfo().getChannelMode('b').orElseThrow();
        this.client.setModeInfoTracking("#meow", ban, true);
        this.addBan("a!*@*");
        Assertions.assertEquals(1, this.client.getChannel("#meow").orElseThrow().getModeInfoList(ban).orElseThrow().size());

        this.client.setModeInfoTracking("#meow", ban, false);
        this.client.getChannel("#meow").orElseThrow(); // Snapshot built while tracking is off
        this.client.setModeInfoTracking("#meow", ban, true);
        this.addBan("b!*@*");
        Assertions.assertEquals(List.of("b!*@*"), this.client.getChannel("#meow").orElseThrow().getModeInfoList(ban).orElseThrow().stream().map(info -> info.getMask().asString()).toList());
    }

    /**
     * Tests a ban change making the channel snapshot stale, and the list
     * given by the ban list listener not being changed afterward.
     */
    @Test
    public void testModeInfoChangeMakesStale() {
        ChannelMode ban = this.client.getServerInfo().getChannelMode('b').orElseThrow();
        this.client.setModeInfoTracking("#meow", ban, true);
        List<ModeInfo> received = new ArrayList<>();
        this.tracker.setChannelModeInfoList("#meow", 'b', received);
        Channel before = this.client.getChannel("#meow").orElseThrow();
        this.addBan("c!*@*");
        Assertions.assertTrue(before.isStale());
        Assertions.assertEquals(1, this.client.getChannel("#meow").orElseThrow().getModeInfoList(ban).orElseThrow().size());
        Assertions.assertTrue(received.isEmpty());

        this.tracker.trackChannelModeInfo("#meow", false, new DefaultModeInfo(this.client, before, ban, "c!*@*", null, null));
        Assertions.assertTrue(this.client.getChannel("#meow").orElseThrow().getModeInfoList(ban).orElseThrow().isEmpty());
    }
}
