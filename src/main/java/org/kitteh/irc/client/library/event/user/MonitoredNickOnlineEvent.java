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
package org.kitteh.irc.client.library.event.user;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.event.abstractbase.MonitoredNickEventBase;
import org.kitteh.irc.client.library.util.ToStringer;

import java.util.Optional;

/**
 * A nick tracked by MONITOR is now online!
 */
public class MonitoredNickOnlineEvent extends MonitoredNickEventBase {
    private final @Nullable String mask;

    /**
     * Constructs the event.
     *
     * @param client the client
     * @param sourceMessage source message
     * @param nick the tracked nick
     * @param mask the full nick!user@host mask, if the server sent it
     */
    public MonitoredNickOnlineEvent(@NonNull Client client, @NonNull ServerMessage sourceMessage, @NonNull String nick, @Nullable String mask) {
        super(client, sourceMessage, nick);
        this.mask = mask;
    }

    /**
     * Gets the full nick!user@host mask of the now-online user, if the
     * server sent it (servers may send only the nick).
     *
     * @return mask if sent
     */
    public @NonNull Optional<String> getMask() {
        return Optional.ofNullable(this.mask);
    }

    @Override
    protected @NonNull ToStringer toStringer() {
        return super.toStringer().add("mask", this.mask);
    }
}
