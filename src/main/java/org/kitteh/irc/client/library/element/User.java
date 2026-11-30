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
package org.kitteh.irc.client.library.element;

import org.jspecify.annotations.NonNull;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.feature.CapabilityManager;
import org.kitteh.irc.client.library.feature.ServerInfo;
import org.kitteh.irc.client.library.util.Sanity;

import java.util.Optional;
import java.util.Set;

/**
 * Represents an IRC user.
 */
public interface User extends MessageReceiver, Staleable {
    /**
     * Identifies a user across nick changes for as long as the client
     * tracks them: from when they're first seen sharing a channel with the
     * client until they share no channels, quit, or the client reconnects. The
     * same user tracked again later gets a new ID, and a user who takes
     * the old nick of a tracked user gets a different one.
     * <p>
     * Ids are compared by value and the client they came from, so they can
     * be used as map keys but have no consistency across sessions.
     *
     * @see #getId()
     * @see Client#getUser(Id)
     */
    final class Id {
        private final Client client;
        private final long value;

        /**
         * Constructs an ID.
         *
         * @param client client tracking the user
         * @param value value unique among the client's IDs
         */
        public Id(@NonNull Client client, long value) {
            this.client = Sanity.nullCheck(client, "Client");
            this.value = value;
        }

        @Override
        public boolean equals(Object o) {
            return (o instanceof Id id) && (id.client == this.client) && (id.value == this.value);
        }

        @Override
        public int hashCode() {
            return (Long.hashCode(this.value) * 31) + System.identityHashCode(this.client);
        }

        @Override
        public @NonNull String toString() {
            return "User.Id[" + this.value + ']';
        }
    }

    /**
     * Gets the Services account this user is signed in to. Only fully
     * functional if the server supports the capabilities account-notify,
     * extended-join, and WHOX and the user and client share a channel.
     *
     * @return the account name if known
     * @see CapabilityManager#getCapabilities()
     * @see ServerInfo#hasWhoXSupport()
     */
    @NonNull Optional<String> getAccount();

    /**
     * Gets, if one is set and known, the away message for the user.
     *
     * @return away message if known
     */
    @NonNull Optional<String> getAwayMessage();

    /**
     * Gets the names of the channels this user is known to be in. The set
     * compares names using the server's case mapping, so {@code
     * contains("#Kitteh")} finds {@code #kitteh}.
     *
     * @return channel names the user is in
     */
    @NonNull Set<String> getChannels();

    /**
     * Gets the user's host.
     *
     * @return user host
     */
    @NonNull String getHost();

    /**
     * Gets the user's nick.
     *
     * @return user nick
     */
    @NonNull String getNick();

    /**
     * Gets a user's operator information, if they have any privileges, noting
     * that this information may not imply actual IRC Operator status but some
     * other IRC network status as well.
     * <p>
     * Example: "is an Operator".
     *
     * @return operator info, or empty if none known
     */
    @NonNull Optional<String> getOperatorInformation();

    /**
     * Gets the user's real name
     *
     * @return real name if known
     */
    @NonNull Optional<String> getRealName();

    /**
     * Gets the name of the server the user is on.
     *
     * @return user's server if known
     */
    @NonNull Optional<String> getServer();

    /**
     * Gets the user's user string.
     *
     * @return user
     */
    @NonNull String getUserString();

    /**
     * Gets the ID the client tracks this user by, which persists
     * across nick changes.
     *
     * @return the ID, or empty if the user wasn't tracked when this
     * snapshot was created
     * @see Id
     */
    @NonNull Optional<Id> getId();

    /**
     * Gets the latest snapshot of this user, following nick changes. This
     * looks up by {@link #getId() Id}, never by nick, so it doesn't return
     * someone else who has since taken this user's nick.
     *
     * @return an updated snapshot if this user is still tracked by the
     * client, empty if not, and empty if this snapshot has no ID
     * @see Client#getUser(Id)
     * @see Client#getUser(String)
     */
    default @NonNull Optional<User> getLatest() {
        return this.getId().flatMap(this.getClient()::getUser);
    }

    /**
     * Gets if the user is away. Known from a WHO reply or a WHOIS, from
     * AWAY messages (IRCv3 away-notify), and, with away-notify enabled,
     * for a user seen joining a channel (who would otherwise be followed
     * by an AWAY). Without away-notify, a value from WHO isn't updated
     * until the next WHO.
     *
     * @return true if away, false if known to not be away, empty if unknown
     * @see #getAwayMessage()
     */
    @NonNull Optional<Boolean> isAway();

    /**
     * Gets if the user is marked as a bot (IRCv3 bot-mode). Known from the
     * user's flags in WHO replies or their WHOIS, which require the server
     * to advertise the {@link ISupportParameter.Bot BOT} ISUPPORT token, or
     * from the bot message tag on something they sent.
     *
     * @return true if a bot, false if known to not be a bot, empty if unknown
     */
    @NonNull Optional<Boolean> isBot();
}
