/*
 * * Copyright (C) 2013-2026 Matt Baxter https://kitteh.org
 *
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use, copy,
 * modify, merge, publish, distribute, sublicense, and/or sell copies
 * of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS
 * BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN
 * ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
 * CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.kitteh.irc.client.library.defaults;

import org.jspecify.annotations.NonNull;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.util.CIKeyMap;

import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Tracks channels with a JOIN sent to the server and no reply yet.
 */
final class PendingJoins {
    static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(30);

    private final Map<String, Long> pending;
    private final LongSupplier nanoTime;

    PendingJoins(@NonNull Client client) {
        this(client, System::nanoTime);
    }

    PendingJoins(@NonNull Client client, @NonNull LongSupplier nanoTime) {
        this.pending = new CIKeyMap<>(client);
        this.nanoTime = nanoTime;
    }

    /**
     * Records the channels of a JOIN line about to be written. Other lines
     * and JOIN 0 are ignored.
     *
     * @param line line being sent, possibly with tags
     */
    void lineSent(@NonNull String line) {
        int start = line.startsWith("@") ? (line.indexOf(' ') + 1) : 0;
        if (!line.regionMatches(true, start, "JOIN ", 0, 5)) {
            return;
        }
        String channels = line.substring(start + 5).strip().split(" +", 2)[0];
        if (channels.startsWith(":")) {
            channels = channels.substring(1);
        }
        if (channels.equals("0")) {
            return;
        }
        long now = this.nanoTime.getAsLong();
        synchronized (this.pending) {
            for (String channel : channels.split(",")) {
                if (!channel.isEmpty()) {
                    this.pending.put(channel, now);
                }
            }
        }
    }

    /**
     * Removes a channel's pending JOIN.
     *
     * @param channel channel name
     * @return true if a JOIN for the channel was pending and had not timed out
     */
    boolean resolve(@NonNull String channel) {
        Long sent;
        synchronized (this.pending) {
            sent = this.pending.remove(channel);
        }
        return (sent != null) && ((this.nanoTime.getAsLong() - sent) <= TIMEOUT_NANOS);
    }

    void clear() {
        synchronized (this.pending) {
            this.pending.clear();
        }
    }
}
