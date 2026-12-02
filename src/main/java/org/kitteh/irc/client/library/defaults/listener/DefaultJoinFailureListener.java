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
package org.kitteh.irc.client.library.defaults.listener;

import org.jspecify.annotations.NonNull;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.event.channel.ChannelJoinFailureEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.client.library.feature.filter.CommandFilter;

import java.util.List;
import java.util.Optional;

/**
 * Default JOIN failure listener, producing events using default classes.
 * <p>
 * A JOIN awaits a reply from when it is written to the connection until the
 * server's first reply naming the channel. As servers handle a client's
 * commands in order, any numeric from 400 up naming a channel with a JOIN
 * awaiting a reply answers that JOIN, and resolves it even when it is not one
 * this listener reports. Servers send JOIN refusals outside 400-599 too, such
 * as InspIRCd's 926 and UnrealIRCd's 972. Lower numerics are left alone, as
 * they include replies to channel queries sent before the JOIN. An IRCv3
 * {@code FAIL JOIN} standard reply resolves the first of its context
 * parameters with a JOIN awaiting a reply, such as the old channel name in
 * {@code FAIL JOIN CHANNEL_RENAMED <old> <new>}, and is otherwise reported
 * only as a {@link org.kitteh.irc.client.library.event.client.FailEvent}.
 * <p>
 * 403, 437, 448, 476, 477 and 479 are also sent for commands other than JOIN,
 * or mean something else on some servers, so they are only reported in reply
 * to a JOIN. For 403, 448, 476 and 479 the channel is then removed from the
 * intended channels. 405 and 471 to 475 only answer a JOIN, so they are always
 * reported, and leave the channel intended.
 *
 * @see ChannelJoinFailureEvent
 */
public class DefaultJoinFailureListener extends AbstractDefaultListenerBase {
    /**
     * Constructs the listener.
     *
     * @param client client
     */
    public DefaultJoinFailureListener(Client.@NonNull WithManagement client) {
        super(client);
    }

    @Handler(priority = Integer.MAX_VALUE - 1)
    public void joinFailure(ClientReceiveNumericEvent event) {
        int numeric = event.getNumeric();
        if (numeric < 400) {
            return;
        }
        List<String> parameters = event.getParameters();
        Optional<ChannelJoinFailureEvent.Reason> reason = ChannelJoinFailureEvent.Reason.getByNumeric(numeric);
        if (reason.isEmpty()) {
            if (parameters.size() > 1) {
                this.getClient().resolvePendingJoin(parameters.get(1)); // Some other refusal, or a reply naming the channel
            }
            return;
        }
        if (parameters.size() < 2) {
            this.trackException(event, "JOIN failure message too short");
            return;
        }
        String channelName = parameters.get(1);
        String message = (parameters.size() > 2) ? parameters.get(2) : null;
        boolean wasPending = this.getClient().resolvePendingJoin(channelName);
        boolean permanent = switch (reason.get()) {
            case NO_SUCH_CHANNEL, FORBIDDEN_CHANNEL, BAD_CHANNEL_MASK, BAD_CHANNEL_NAME -> true;
            default -> false;
        };
        boolean ambiguous = switch (reason.get()) {
            case NO_SUCH_CHANNEL, TEMPORARILY_UNAVAILABLE, FORBIDDEN_CHANNEL, BAD_CHANNEL_MASK, NEEDS_REGISTRATION, BAD_CHANNEL_NAME -> true;
            default -> false;
        };
        if (ambiguous && (!wasPending || this.getTracker().getTrackedChannel(channelName).isPresent())) {
            return; // Reply to some other command
        }
        boolean removed = permanent && this.getClient().getIntendedChannels().contains(channelName);
        if (removed) {
            this.getClient().removeIntendedChannel(channelName);
        }
        this.fire(new ChannelJoinFailureEvent(this.getClient(), event.getSource(), channelName, reason.get(), message, removed));
    }

    @CommandFilter("FAIL")
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void failJoin(ClientReceiveCommandEvent event) {
        List<String> parameters = event.getParameters();
        // FAIL <command> <code> [<context>...] <description>
        if ((parameters.size() < 4) || !"JOIN".equalsIgnoreCase(parameters.getFirst())) {
            return;
        }
        for (String context : parameters.subList(2, parameters.size() - 1)) {
            if (this.getClient().resolvePendingJoin(context)) {
                return;
            }
        }
    }
}
