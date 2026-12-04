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
import org.jspecify.annotations.Nullable;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.defaults.element.DefaultUser;
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.element.mode.ChannelUserMode;
import org.kitteh.irc.client.library.event.helper.ClientEvent;
import org.kitteh.irc.client.library.event.helper.ClientReceiveServerMessageEvent;
import org.kitteh.irc.client.library.exception.KittehServerMessageException;
import org.kitteh.irc.client.library.feature.ActorTracker;
import org.kitteh.irc.client.library.feature.EventManager;
import org.kitteh.irc.client.library.util.ToStringer;

import java.util.Optional;

/**
 * A base for listening to server message events.
 */
public class AbstractDefaultListenerBase {
    private final Client.WithManagement client;

    /**
     * Constructs the listener.
     *
     * @param client client
     */
    public AbstractDefaultListenerBase(Client.@NonNull WithManagement client) {
        this.client = client;
    }

    @Override
    public @NonNull String toString() {
        return new ToStringer(this).toString();
    }

    /**
     * Gets the client.
     *
     * @return client
     */
    protected Client.@NonNull WithManagement getClient() {
        return this.client;
    }

    /**
     * Fires an event. Convenience method.
     *
     * @param event event to fire
     * @see EventManager#callEvent(Object)
     */
    protected void fire(@NonNull ClientEvent event) {
        this.client.getEventManager().callEvent(event);
    }

    /**
     * Fires an exception in processing a server message event.
     *
     * @param event event causing trouble
     * @param reason reason for the trouble
     */
    protected void trackException(@NonNull ClientReceiveServerMessageEvent event, @NonNull String reason) {
        this.client.getExceptionListener().queue(new KittehServerMessageException(event.getServerMessage(), reason));
    }

    /**
     * Gets if a nick is the client's current nick, per the server's
     * casemapping.
     *
     * @param nick nick to check
     * @return true if the nick is the client's
     */
    protected boolean isSelf(@NonNull String nick) {
        return this.client.getServerInfo().getCaseMapping().areEqualIgnoringCase(nick, this.client.getNick());
    }

    /**
     * Gets the actor tracker. Convenience method.
     *
     * @return actor tracker
     * @see Client.WithManagement#getActorTracker()
     */
    protected @NonNull ActorTracker getTracker() {
        return this.client.getActorTracker();
    }

    /**
     * Updates the client's own tracked user's operator information after
     * learning whether it is an operator, keeping existing details (such as
     * from WHOIS) when it still is.
     *
     * @param oper true if the client is an operator
     */
    protected void trackSelfOper(boolean oper) {
        String nick = this.client.getNick();
        if (!oper) {
            this.getTracker().setUserOperString(nick, null);
        } else if (this.getTracker().getTrackedUser(nick).flatMap(User::getOperatorInformation).isEmpty()) {
            this.getTracker().setUserOperString(nick, "*");
        }
    }

    /**
     * Information about the target of a message.
     */
    protected static class MessageTargetInfo {
        private MessageTargetInfo() {
        }

        /**
         * A targeted channel.
         */
        public static class ChannelInfo extends MessageTargetInfo {
            private final Channel channel;

            private ChannelInfo(Channel channel) {
                this.channel = channel;
            }

            /**
             * Gets the channel.
             *
             * @return channel
             */
            public @NonNull Channel getChannel() {
                return this.channel;
            }

            @Override
            public @NonNull String toString() {
                return new ToStringer(this).toString();
            }
        }

        /**
         * A channel targeted with a prefix.
         */
        public static class TargetedChannel extends MessageTargetInfo {
            private final Channel channel;
            private final ChannelUserMode prefix;

            private TargetedChannel(Channel channel, ChannelUserMode prefix) {
                this.channel = channel;
                this.prefix = prefix;
            }

            /**
             * Gets the channel.
             *
             * @return channel
             */
            public @NonNull Channel getChannel() {
                return this.channel;
            }

            /**
             * Gets the prefix.
             *
             * @return prefix
             */
            public @NonNull ChannelUserMode getPrefix() {
                return this.prefix;
            }

            @Override
            public @NonNull String toString() {
                return new ToStringer(this).toString();
            }
        }

        /**
         * A private message received.
         */
        public static class Private extends MessageTargetInfo {
            static final Private INSTANCE = new Private();

            private Private() {
            }

            @Override
            public @NonNull String toString() {
                return new ToStringer(this).toString();
            }
        }
    }

    /**
     * Creates a copy of a user snapshot with some details changed, for
     * users the tracker isn't tracking (and so can't produce a new snapshot).
     *
     * @param user user snapshot to copy
     * @param userString new user string, or null to keep it
     * @param host new host, or null to keep it
     * @param realName new real name, or null to keep it
     * @return new user snapshot
     */
    protected @NonNull User copyUntrackedUser(@NonNull User user, @Nullable String userString, @Nullable String host, @Nullable String realName) {
        String newUserString = (userString == null) ? user.getUserString() : userString;
        String newHost = (host == null) ? user.getHost() : host;
        return new DefaultUser(this.getClient(), user.getId().orElse(null), user.getNick() + '!' + newUserString + '@' + newHost, user.getAccount().orElse(null), user.getAwayMessage().orElse(null),
                user.getNick(), newUserString, newHost, user.isAway().orElse(null), user.getOperatorInformation().orElse(null),
                (realName == null) ? user.getRealName().orElse(null) : realName, user.getServer().orElse(null), user.getChannels(), user.isBot().orElse(null));
    }

    /**
     * Gets the relevant info about a message target.
     *
     * @param target target in string form
     * @return target in specific object form
     */
    protected @NonNull MessageTargetInfo getTypeByTarget(@NonNull String target) {
        Optional<Channel> channel = this.getTracker().getChannel(target);
        Optional<ChannelUserMode> prefix = this.getClient().getServerInfo().getTargetedChannelInfo(target);
        if (prefix.isPresent()) {
            return new MessageTargetInfo.TargetedChannel(this.getTracker().getChannel(target.substring(1)).get(), prefix.get());
        } else if (channel.isPresent()) {
            return new MessageTargetInfo.ChannelInfo(channel.get());
        }
        return MessageTargetInfo.Private.INSTANCE;
    }
}
