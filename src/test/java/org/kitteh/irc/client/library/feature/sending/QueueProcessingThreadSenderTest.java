package org.kitteh.irc.client.library.feature.sending;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.mockito.Mockito;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Tests the sending queue's duplicate check.
 */
public class QueueProcessingThreadSenderTest {
    /**
     * Sender that holds each message in checkReady until released.
     */
    private static class HoldingSender extends QueueProcessingThreadSender {
        private final CountDownLatch holding = new CountDownLatch(1);
        private final CountDownLatch release = new CountDownLatch(1);

        HoldingSender(Client client) {
            super(client, "Test");
        }

        @Override
        protected boolean checkReady(@NonNull String message) {
            this.holding.countDown();
            try {
                return this.release.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                return false;
            }
        }
    }

    /**
     * Tests a message taken from the queue but not yet sent still counting as queued.
     */
    @Test
    public void testContainsMessageWaitingToSend() throws InterruptedException {
        Client client = Mockito.mock(Client.class);
        Mockito.when(client.getName()).thenReturn("Test");
        HoldingSender sender = new HoldingSender(client);
        try {
            List<String> sent = new CopyOnWriteArrayList<>();
            CountDownLatch sentLatch = new CountDownLatch(1);
            sender.beginSending(message -> {
                sent.add(message);
                sentLatch.countDown();
            });
            sender.queue("WHO #meow");
            Assertions.assertTrue(sender.holding.await(10, TimeUnit.SECONDS));
            Assertions.assertTrue(sender.getQueue().isEmpty());
            Assertions.assertTrue(sender.contains("WHO #meow"));
            Assertions.assertFalse(sender.contains("WHO #purr"));
            sender.release.countDown();
            Assertions.assertTrue(sentLatch.await(10, TimeUnit.SECONDS));
            Assertions.assertEquals(List.of("WHO #meow"), sent);
            // The consumer runs before inFlight is cleared, so wait for the clear
            long deadline = System.currentTimeMillis() + 10000;
            while (sender.contains("WHO #meow") && (System.currentTimeMillis() < deadline)) {
                Thread.onSpinWait();
            }
            Assertions.assertFalse(sender.contains("WHO #meow"));
        } finally {
            sender.shutdown();
        }
    }
}
