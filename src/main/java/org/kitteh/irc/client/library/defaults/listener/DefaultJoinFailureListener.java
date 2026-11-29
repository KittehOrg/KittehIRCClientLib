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

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.NonNull;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.event.channel.ChannelJoinFailureEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.feature.filter.NumericFilter;

import java.util.List;
import java.util.Optional;

/**
 * Default JOIN failure listener, producing events using default classes.
 * <p>
 * 403, 437, 476 and 477 are also sent for commands other than JOIN, or mean
 * something else on some servers, so they are only reported for a channel the
 * client intends to be in but is not. For 403 and 476 that channel is then
 * removed from the intended channels. Other failures leave the channel
 * intended.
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

    @NumericFilter(403) // No such channel
    @NumericFilter(405) // Too many channels
    @NumericFilter(437) // Temporarily unavailable
    @NumericFilter(471) // Channel is full
    @NumericFilter(473) // Invite only
    @NumericFilter(474) // Banned
    @NumericFilter(475) // Bad key
    @NumericFilter(476) // Bad channel mask
    @NumericFilter(477) // Needs registration
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void joinFailure(ClientReceiveNumericEvent event) {
        Optional<ChannelJoinFailureEvent.Reason> reason = ChannelJoinFailureEvent.Reason.getByNumeric(event.getNumeric());
        if (reason.isEmpty()) {
            return;
        }
        List<String> parameters = event.getParameters();
        if (parameters.size() < 2) {
            this.trackException(event, "JOIN failure message too short");
            return;
        }
        String channelName = parameters.get(1);
        String message = (parameters.size() > 2) ? parameters.get(2) : null;
        boolean permanent = switch (reason.get()) {
            case NO_SUCH_CHANNEL, BAD_CHANNEL_MASK -> true;
            default -> false;
        };
        boolean ambiguous = switch (reason.get()) {
            case NO_SUCH_CHANNEL, TEMPORARILY_UNAVAILABLE, BAD_CHANNEL_MASK, NEEDS_REGISTRATION -> true;
            default -> false;
        };
        if (ambiguous && (!this.getClient().getIntendedChannels().contains(channelName) || this.getTracker().getTrackedChannel(channelName).isPresent())) {
            return; // Reply to some other command
        }
        if (permanent) {
            this.getClient().removeIntendedChannel(channelName);
        }
        this.fire(new ChannelJoinFailureEvent(this.getClient(), event.getSource(), channelName, reason.get(), message, permanent));
    }
}
