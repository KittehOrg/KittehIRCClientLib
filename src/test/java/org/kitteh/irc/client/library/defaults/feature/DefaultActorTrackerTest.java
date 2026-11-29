package org.kitteh.irc.client.library.defaults.feature;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultModeStatus;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultModeStatusList;
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.ISupportParameter;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.element.mode.ChannelMode;
import org.kitteh.irc.client.library.element.mode.ChannelUserMode;
import org.kitteh.irc.client.library.element.mode.ModeStatus;
import org.kitteh.irc.client.library.feature.CaseMapping;
import org.kitteh.irc.client.library.feature.ServerInfo;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tests the DefaultActorTracker.
 */
public class DefaultActorTrackerTest {
    private DefaultActorTracker tracker;
    private CaseMapping caseMapping = CaseMapping.ASCII;
    private ServerInfo.WithManagement serverInfo;

    @BeforeEach
    public void before() {
        Client.WithManagement client = Mockito.mock(Client.WithManagement.class);
        ServerInfo.WithManagement serverInfo = Mockito.mock(ServerInfo.WithManagement.class);
        this.serverInfo = serverInfo;
        Mockito.when(serverInfo.getCaseMapping()).thenAnswer(invocation -> this.caseMapping);
        Mockito.when(client.getServerInfo()).thenReturn(serverInfo);
        Mockito.when(client.getNick()).thenReturn("Me");
        this.tracker = new DefaultActorTracker(client);
    }

    private Channel join(String channel, String... users) {
        this.tracker.trackChannel(channel);
        for (String user : users) {
            this.tracker.trackChannelUser(channel, (User) this.tracker.getActor(user), Set.of());
        }
        return this.tracker.getTrackedChannel(channel).orElseThrow();
    }

    /**
     * Tests that channel user lookups follow the casemapping.
     */
    @Test
    public void channelGetUserIgnoresCase() {
        Channel channel = this.join("#kitteh", "Kitteh!kitteh@kitteh.test", "Kat[]!kat@kitteh.test");
        Assertions.assertEquals("Kitteh", channel.getUser("KITTEH").orElseThrow().getNick());
        Assertions.assertEquals("Kat[]", channel.getUser("kat[]").orElseThrow().getNick());
        Assertions.assertTrue(channel.getUser("kat{}").isEmpty());
        Assertions.assertTrue(channel.getMember("KITTEH").isPresent());

        this.caseMapping = CaseMapping.RFC1459;
        Assertions.assertEquals("Kat[]", channel.getUser("KAT{}").orElseThrow().getNick());
    }

    /**
     * Tests channel user lookups with a Unicode casemapping.
     */
    @Test
    public void channelGetUserRfc8265() {
        this.caseMapping = CaseMapping.RFC8265;
        Channel channel = this.join("#ΣΟΦΊΑ", "Σοφία!sofia@kitteh.test");
        Assertions.assertEquals("Σοφία", channel.getUser("ΣΟΦΊΑ").orElseThrow().getNick());
        Assertions.assertEquals("Σοφία", channel.getUser("σοφία").orElseThrow().getNick());
        Assertions.assertEquals("#ΣΟΦΊΑ", this.tracker.getTrackedChannel("#σοφία").orElseThrow().getName());
    }

    private String memberNicks(String channel) {
        return this.tracker.getTrackedChannel(channel).orElseThrow().getMembers().stream().map(Channel.Member::getNick).toList().toString();
    }

    /**
     * Tests a member's nick taking the latest spelling the server sent, as
     * when NAMES spells it differently from the JOIN.
     */
    @Test
    public void memberNickLatestSpelling() {
        ChannelUserMode op = Mockito.mock(ChannelUserMode.class);
        Mockito.when(op.getChar()).thenReturn('o');
        this.join("#kitteh", "KITTEH!kitteh@kitteh.test");
        this.tracker.trackChannelNick("#kitteh", "Kitteh", Set.of(op));
        Channel channel = this.tracker.getTrackedChannel("#kitteh").orElseThrow();
        Assertions.assertEquals("[Kitteh]", this.memberNicks("#kitteh"));
        Assertions.assertEquals(1, channel.getMember("kitteh").orElseThrow().getModes().size());
    }

    /**
     * Tests members whose nicks become equal under a new case mapping being
     * folded into one, so no listed member is unfindable or left behind.
     */
    @Test
    public void caseMappingChangeFoldsMembers() {
        this.join("#kitteh", "a[!x@kitteh.test", "a{!y@kitteh.test");
        Assertions.assertEquals("[a[, a{]", this.memberNicks("#kitteh"));
        this.caseMapping = CaseMapping.RFC1459;
        this.tracker.trackChannelNick("#kitteh", "z", Set.of()); // A change, so the next snapshot is built under RFC1459
        Channel channel = this.tracker.getTrackedChannel("#kitteh").orElseThrow();
        Assertions.assertEquals("[a[, z]", this.memberNicks("#kitteh"));
        Assertions.assertEquals("a[", channel.getMember("A{").orElseThrow().getNick());

        this.tracker.trackUserPart("#kitteh", "a{");
        Assertions.assertEquals("[z]", this.memberNicks("#kitteh"));
        this.tracker.trackUserPart("#kitteh", "a[");
        Assertions.assertEquals("[z]", this.memberNicks("#kitteh"));
    }

    /**
     * Tests a PREFIX change re-sorting members' modes, even with no other
     * change to the channel.
     */
    @Test
    public void prefixChangeResortsModes() {
        ChannelUserMode op = Mockito.mock(ChannelUserMode.class);
        Mockito.when(op.getChar()).thenReturn('o');
        ChannelUserMode voice = Mockito.mock(ChannelUserMode.class);
        Mockito.when(voice.getChar()).thenReturn('v');
        this.join("#kitteh");
        this.tracker.trackChannelNick("#kitteh", "Kitteh", Set.of(op, voice));
        Channel before = this.tracker.getTrackedChannel("#kitteh").orElseThrow();
        Assertions.assertEquals(List.of(op, voice), List.copyOf(before.getMember("Kitteh").orElseThrow().getModes()));

        ISupportParameter.Prefix prefix = Mockito.mock(ISupportParameter.Prefix.class);
        Mockito.when(prefix.getModes()).thenReturn(List.of(voice, op));
        Mockito.when(this.serverInfo.getISupportParameter("PREFIX", ISupportParameter.Prefix.class)).thenReturn(Optional.of(prefix));
        Channel after = this.tracker.getTrackedChannel("#kitteh").orElseThrow();
        Assertions.assertTrue(this.tracker.isStale(before));
        Assertions.assertEquals(List.of(voice, op), List.copyOf(after.getMember("Kitteh").orElseThrow().getModes()));
        Assertions.assertSame(after, this.tracker.getTrackedChannel("#kitteh").orElseThrow());
    }

    /**
     * Tests a snapshot built from old state, and cached after a change made
     * while it was being built, not being served afterward. The build is
     * paused after copying the topic, when it asks for PREFIX (the second
     * time; the first is the check before the cached snapshot is used).
     */
    @Test
    public void snapshotBuiltDuringChangeNotServed() throws InterruptedException {
        this.join("#kitteh");
        this.tracker.setChannelTopic("#kitteh", "old");
        CountDownLatch building = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicReference<Thread> builderThread = new AtomicReference<>();
        AtomicInteger builderPrefixLookups = new AtomicInteger();
        Mockito.when(this.serverInfo.getISupportParameter(Mockito.eq("PREFIX"), Mockito.any())).thenAnswer(invocation -> {
            if ((Thread.currentThread() == builderThread.get()) && (builderPrefixLookups.incrementAndGet() == 2)) {
                building.countDown();
                Assertions.assertTrue(release.await(5, TimeUnit.SECONDS));
            }
            return Optional.empty();
        });
        AtomicReference<Channel> built = new AtomicReference<>();
        Thread builder = new Thread(() -> built.set(this.tracker.getTrackedChannel("#kitteh").orElseThrow()));
        builderThread.set(builder);
        builder.start();
        Assertions.assertTrue(building.await(5, TimeUnit.SECONDS));
        this.tracker.setChannelTopic("#kitteh", "new"); // The "input thread" changes state mid-build
        release.countDown();
        builder.join(5000);

        Assertions.assertEquals("old", built.get().getTopic().getValue().orElseThrow());
        Assertions.assertTrue(this.tracker.isStale(built.get()));
        Channel latest = this.tracker.getTrackedChannel("#kitteh").orElseThrow();
        Assertions.assertEquals("new", latest.getTopic().getValue().orElseThrow());
        Assertions.assertFalse(this.tracker.isStale(latest));
        Assertions.assertSame(latest, this.tracker.getTrackedChannel("#kitteh").orElseThrow());
    }

    /**
     * Tests a mode change for a nick not listed in the channel adding them,
     * and the user's channels following.
     */
    @Test
    public void modeForUnlistedNickUpdatesUserChannels() {
        ChannelUserMode op = Mockito.mock(ChannelUserMode.class);
        Mockito.when(op.getChar()).thenReturn('o');
        this.join("#a", "Kitteh!kitteh@kitteh.test");
        this.join("#b");
        Assertions.assertEquals(Set.of("#a"), this.tracker.getTrackedUser("Kitteh").orElseThrow().getChannels());
        this.tracker.updateChannelModes("#b", DefaultModeStatusList.of(new DefaultModeStatus<ChannelMode>(ModeStatus.Action.ADD, op, "Kitteh")));
        Assertions.assertEquals(Set.of("#a", "#b"), this.tracker.getTrackedUser("Kitteh").orElseThrow().getChannels());
    }

    /**
     * Tests a user snapshot built during a nick change, after the user is
     * renamed but before the channels are, not being served afterward. The
     * change is paused when it looks up the old nick's key for the channels.
     */
    @Test
    public void userSnapshotDuringNickChangeNotServed() throws InterruptedException {
        this.join("#kitteh", "Kitteh!kitteh@kitteh.test");
        Thread inputThread = Thread.currentThread();
        AtomicBoolean armed = new AtomicBoolean(true);
        CountDownLatch paused = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        Mockito.when(this.serverInfo.getCaseMapping()).thenAnswer(invocation -> {
            if ((Thread.currentThread() == inputThread) && armed.get() && this.calledFrom("key", "trackUserNickChange")) {
                armed.set(false);
                paused.countDown();
                Assertions.assertTrue(release.await(5, TimeUnit.SECONDS));
            }
            return this.caseMapping;
        });
        AtomicReference<Set<String>> midway = new AtomicReference<>();
        Thread reader = new Thread(() -> {
            try {
                if (paused.await(5, TimeUnit.SECONDS)) {
                    midway.set(this.tracker.getTrackedUser("Kat").orElseThrow().getChannels());
                }
            } catch (InterruptedException ignored) {
            } finally {
                release.countDown();
            }
        });
        reader.start();
        this.tracker.trackUserNickChange("Kitteh", "Kat");
        reader.join(5000);

        Assertions.assertEquals(Set.of(), midway.get()); // Built midway, before the channels were renamed
        Assertions.assertEquals(Set.of("#kitteh"), this.tracker.getTrackedUser("Kat").orElseThrow().getChannels());
        User member = this.tracker.getTrackedChannel("#kitteh").orElseThrow().getMember("Kat").orElseThrow().getUser().orElseThrow();
        Assertions.assertEquals(Set.of("#kitteh"), member.getChannels());
    }

    private boolean calledFrom(String method, String caller) {
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        for (int i = 0; i < (stack.length - 1); i++) {
            if (stack[i].getMethodName().equals(method) && stack[i + 1].getMethodName().equals(caller)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Tests reading snapshots on several threads while the tracker changes,
     * which must not throw, and must end up showing the final state.
     */
    @Test
    public void concurrentSnapshotsWhileChanging() throws Exception {
        this.join("#kitteh", "Me!me@kitteh.test");
        AtomicBoolean done = new AtomicBoolean();
        List<Throwable> errors = new CopyOnWriteArrayList<>();
        List<Thread> readers = new ArrayList<>();
        for (int r = 0; r < 4; r++) {
            Thread reader = new Thread(() -> {
                try {
                    while (!done.get()) {
                        Channel channel = this.tracker.getTrackedChannel("#kitteh").orElseThrow();
                        channel.getMembers().forEach(member -> member.getUser().ifPresent(User::isAway));
                        channel.getTopic().getValue();
                        this.tracker.getTrackedUser("U1").ifPresent(User::getChannels);
                    }
                } catch (Throwable t) {
                    errors.add(t);
                }
            });
            readers.add(reader);
            reader.start();
        }
        for (int i = 0; i < 3000; i++) {
            String nick = "U" + (i % 20);
            if (this.tracker.getTrackedUser(nick).isEmpty()) {
                this.tracker.trackChannelUser("#kitteh", (User) this.tracker.getActor(nick + "!u@kitteh.test"), Set.of());
            } else if ((i % 3) == 0) {
                this.tracker.trackUserPart("#kitteh", nick);
            } else {
                this.tracker.setUserAway(nick, ((i % 2) == 0) ? "away " + i : null);
            }
            this.tracker.setChannelTopic("#kitteh", "topic " + i);
        }
        done.set(true);
        for (Thread reader : readers) {
            reader.join(5000);
        }
        Assertions.assertEquals(List.of(), errors);

        Channel channel = this.tracker.getTrackedChannel("#kitteh").orElseThrow();
        Assertions.assertEquals("topic 2999", channel.getTopic().getValue().orElseThrow());
        for (Channel.Member member : channel.getMembers()) {
            User tracked = this.tracker.getTrackedUser(member.getNick()).orElseThrow();
            Assertions.assertSame(tracked, member.getUser().orElseThrow(), member.getNick());
        }
    }
}
