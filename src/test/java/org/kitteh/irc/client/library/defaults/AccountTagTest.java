package org.kitteh.irc.client.library.defaults;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.MessageTag;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.user.UserAccountStatusEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Tests tracking accounts from the account-tag capability's tag.
 */
public class AccountTagTest {
    public static class Recorder {
        private final List<String> accounts = new CopyOnWriteArrayList<>();
        private final List<MessageTag> tags = new CopyOnWriteArrayList<>();
        private volatile CountDownLatch latch = new CountDownLatch(1);

        @Handler
        public void account(UserAccountStatusEvent event) {
            this.accounts.add(event.getActor().getNick() + '=' + event.getAccount().orElse("*"));
        }

        @Handler
        public void command(ClientReceiveCommandEvent event) {
            if ("NOTICE".equals(event.getCommand())) {
                this.latch.countDown();
            } else {
                event.getServerMessage().getTag("account").ifPresent(this.tags::add);
            }
        }
    }

    private Client.WithManagement client;
    private Recorder recorder;

    @BeforeEach
    public void setUp() {
        this.client = (Client.WithManagement) Client.builder().nick("Kitteh").build();
        this.recorder = new Recorder();
        this.client.getEventManager().registerEventListener(this.recorder);
    }

    @AfterEach
    public void tearDown() {
        this.client.shutdown();
    }

    private void sync() throws InterruptedException {
        this.client.processLine(":irc.srv NOTICE Kitteh :sync");
        Assertions.assertTrue(this.recorder.latch.await(5, TimeUnit.SECONDS));
        this.recorder.latch = new CountDownLatch(1);
    }

    private Optional<String> account(String nick) {
        return this.client.getActorTracker().getTrackedUser(nick).orElseThrow().getAccount();
    }

    private void join(boolean accountTag) throws InterruptedException {
        if (accountTag) {
            this.client.processLine(":irc.srv CAP * ACK :account-tag");
        }
        this.client.processLine(":irc.srv 001 Kitteh :Welcome");
        this.client.processLine(":Kitteh!k@kitteh.test JOIN #meow");
        this.client.processLine(":Bob!b@bob.test JOIN #meow");
        this.sync();
    }

    @Test
    public void testAccountTracked() throws InterruptedException {
        this.join(true);
        Assertions.assertEquals(Optional.empty(), this.account("Bob"));

        this.client.processLine("@account=bob :Bob!b@bob.test PRIVMSG #meow :logged in");
        this.sync();
        Assertions.assertEquals(Optional.of("bob"), this.account("Bob"));
        Assertions.assertInstanceOf(MessageTag.Account.class, this.recorder.tags.getFirst());
        Assertions.assertEquals("bob", ((MessageTag.Account) this.recorder.tags.getFirst()).getAccount());

        // Same account again: no event
        this.client.processLine("@account=bob :Bob!b@bob.test PRIVMSG #meow :still here");
        this.sync();

        // Batched (maybe replayed history): ignored
        this.client.processLine("@account=old;batch=hist :Bob!b@bob.test PRIVMSG #meow :from the past");
        this.sync();
        Assertions.assertEquals(Optional.of("bob"), this.account("Bob"));

        // ACCOUNT carries the previous account in the tag; only the ACCOUNT handler's change applies
        this.client.processLine("@account=bob :Bob!b@bob.test ACCOUNT robert");
        this.sync();
        Assertions.assertEquals(Optional.of("robert"), this.account("Bob"));

        // No tag: logged out
        this.client.processLine(":Bob!b@bob.test PRIVMSG #meow :logged out");
        this.sync();
        Assertions.assertEquals(Optional.empty(), this.account("Bob"));

        Assertions.assertEquals(List.of("Bob=bob", "Bob=robert", "Bob=*"), this.recorder.accounts);
    }

    @Test
    public void testIgnoredWithoutCapability() throws InterruptedException {
        this.join(false);
        this.client.processLine("@account=bob :Bob!b@bob.test PRIVMSG #meow :hi");
        this.sync();
        Assertions.assertEquals(Optional.empty(), this.account("Bob"));
        Assertions.assertEquals(List.of(), this.recorder.accounts);
    }

    @Test
    public void testLoggedInTracksSelf() throws InterruptedException {
        this.join(false);
        Assertions.assertEquals(Optional.empty(), this.client.getAccount());
        this.client.processLine(":irc.srv 900 Kitteh Kitteh!k@kitteh.test kittyacct :You are now logged in as kittyacct");
        this.sync();
        Assertions.assertEquals(Optional.of("kittyacct"), this.client.getAccount());
        Assertions.assertEquals(Optional.of("kittyacct"), this.account("Kitteh"));
        this.client.processLine(":irc.srv 901 Kitteh Kitteh!k@kitteh.test :You are now logged out");
        this.sync();
        Assertions.assertEquals(Optional.empty(), this.client.getAccount());
        Assertions.assertEquals(Optional.empty(), this.account("Kitteh"));
    }
}
