package org.kitteh.irc.client.library.defaults;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.event.batch.ClientBatchEndEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Tests that nested batches keep their messages in order.
 */
public class BatchNestingTest {
    public static class Recorder {
        private final List<String> seen = new CopyOnWriteArrayList<>();
        private final CountDownLatch latch = new CountDownLatch(1);

        @Handler
        public void command(ClientReceiveCommandEvent event) {
            if ("NOTICE".equals(event.getCommand())) {
                this.latch.countDown();
            } else if ("BATCH".equals(event.getCommand())) {
                this.seen.add("BATCH " + event.getParameters().getFirst());
            } else {
                this.seen.add(event.getCommand() + ' ' + event.getParameters().getFirst());
            }
        }

        @Handler
        public void end(ClientBatchEndEvent event) {
            this.seen.add("end " + event.getReferenceTag().getReferenceTag() + ' ' + event.getReferenceTag().getEvents().size());
        }
    }

    private Client client;

    @BeforeEach
    public void setUp() {
        this.client = Client.builder().build();
    }

    @AfterEach
    public void tearDown() {
        this.client.shutdown();
    }

    @Test
    public void testNestedBatch() throws InterruptedException {
        Recorder recorder = new Recorder();
        this.client.getEventManager().registerEventListener(recorder);
        Client.WithManagement managed = (Client.WithManagement) this.client;
        managed.processLine(":irc.srv BATCH +outer example.com/outer");
        managed.processLine("@batch=outer :irc.srv BATCH +inner example.com/inner");
        managed.processLine("@batch=inner :irc.srv FOO one");
        managed.processLine("@batch=outer :irc.srv FOO two");
        managed.processLine("@batch=inner :irc.srv FOO three");
        managed.processLine("@batch=outer :irc.srv BATCH -inner");
        managed.processLine(":irc.srv BATCH -outer");
        managed.processLine(":irc.srv FOO after");
        managed.processLine(":irc.srv NOTICE Kitteh :sync");
        Assertions.assertTrue(recorder.latch.await(5, TimeUnit.SECONDS));
        Assertions.assertEquals(List.of(
                "BATCH +outer",
                "end outer 5",
                "BATCH +inner",
                "FOO two",
                "end inner 2",
                "FOO one",
                "FOO three",
                "BATCH -inner",
                "BATCH -outer",
                "FOO after"
        ), recorder.seen);
    }
}
