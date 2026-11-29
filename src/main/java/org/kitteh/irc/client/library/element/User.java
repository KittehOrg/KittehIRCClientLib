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

import java.util.Optional;
import java.util.Set;

/**
 * Represents an IRC user.
 */
public interface User extends MessageReceiver, Staleable {
    /**
     * Gets the Services account this user is signed into. Only fully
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
     * Gets the latest snapshot of this user, looked up by nick.
     *
     * @return an updated snapshot if a user with this nick is currently
     * tracked by the client
     * @see Client#getUser(String)
     */
    default @NonNull Optional<User> getLatest() {
        return this.getClient().getUser(this.getNick());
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
