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
package org.kitteh.irc.client.library.event.channel;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.event.abstractbase.ServerMessageEventBase;
import org.kitteh.irc.client.library.util.Sanity;
import org.kitteh.irc.client.library.util.ToStringer;

import java.util.Optional;

/**
 * The server has refused to let the client join a channel.
 * <p>
 * Fired by the default listener for the numerics a server sends in reply to a failed JOIN.
 * Numerics whose meaning differs between servers, such as 437 and 477, are not reported here and can be handled by
 * listening to {@link org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent}.
 * <p>
 * For {@link Reason#NO_SUCH_CHANNEL} and {@link Reason#BAD_CHANNEL_MASK}, which servers also send for other commands,
 * this event is only fired for a channel the client intends to be in but is not, and the channel is then removed from
 * {@link Client.WithManagement#getIntendedChannels()}. For the other reasons the channel remains intended, so a later
 * INVITE to it still makes the client join.
 */
public class ChannelJoinFailureEvent extends ServerMessageEventBase {
    /**
     * Why the join failed.
     */
    public enum Reason {
        /**
         * 403 ERR_NOSUCHCHANNEL: the channel does not exist.
         */
        NO_SUCH_CHANNEL(403),
        /**
         * 405 ERR_TOOMANYCHANNELS: the client is in as many channels as the
         * server allows.
         */
        TOO_MANY_CHANNELS(405),
        /**
         * 471 ERR_CHANNELISFULL: the channel's user limit (+l) is reached.
         */
        CHANNEL_FULL(471),
        /**
         * 473 ERR_INVITEONLYCHAN: the channel is invite only (+i).
         */
        INVITE_ONLY(473),
        /**
         * 474 ERR_BANNEDFROMCHAN: the client is banned (+b).
         */
        BANNED(474),
        /**
         * 475 ERR_BADCHANNELKEY: the key (+k) was wrong or missing.
         */
        BAD_KEY(475),
        /**
         * 476 ERR_BADCHANMASK: the channel name is not valid.
         */
        BAD_CHANNEL_MASK(476);

        private final int numeric;

        Reason(int numeric) {
            this.numeric = numeric;
        }

        /**
         * Gets the numeric the server sends for this reason.
         *
         * @return numeric
         */
        public int getNumeric() {
            return this.numeric;
        }

        /**
         * Gets the reason for a numeric.
         *
         * @param numeric numeric
         * @return reason, if the numeric is one of the reasons
         */
        public static @NonNull Optional<Reason> getByNumeric(int numeric) {
            for (Reason reason : values()) {
                if (reason.numeric == numeric) {
                    return Optional.of(reason);
                }
            }
            return Optional.empty();
        }
    }

    private final String channelName;
    private final Reason reason;
    private final String message;
    private final boolean removedFromIntended;

    /**
     * Creates the event.
     *
     * @param client client for which this is occurring
     * @param sourceMessage source message
     * @param channelName name of the channel, as sent by the server
     * @param reason why the join failed
     * @param message the server's message text, or null if none was sent
     * @param removedFromIntended true if the channel is no longer one the client intends to join
     */
    public ChannelJoinFailureEvent(@NonNull Client client, @NonNull ServerMessage sourceMessage, @NonNull String channelName, @NonNull Reason reason, @Nullable String message, boolean removedFromIntended) {
        super(client, sourceMessage);
        this.channelName = Sanity.nullCheck(channelName, "Channel name");
        this.reason = Sanity.nullCheck(reason, "Reason");
        this.message = (message == null) ? "" : message;
        this.removedFromIntended = removedFromIntended;
    }

    /**
     * Gets the name of the channel, as sent by the server. This may not be a valid channel name, for example with {@link Reason#BAD_CHANNEL_MASK}.
     *
     * @return channel name
     */
    public @NonNull String getChannelName() {
        return this.channelName;
    }

    /**
     * Gets why the join failed.
     *
     * @return reason
     */
    public @NonNull Reason getReason() {
        return this.reason;
    }

    /**
     * Gets the server's message text, which varies between servers.
     *
     * @return message, or an empty string if none was sent
     */
    public @NonNull String getMessage() {
        return this.message;
    }

    /**
     * Gets if the channel was removed from the channels the client intends to join, as the failure is considered permanent.
     *
     * @return true if no longer intended
     */
    public boolean isRemovedFromIntended() {
        return this.removedFromIntended;
    }

    @Override
    protected @NonNull ToStringer toStringer() {
        return super.toStringer().add("channelName", this.channelName).add("reason", this.reason).add("message", this.message).add("removedFromIntended", this.removedFromIntended);
    }
}
