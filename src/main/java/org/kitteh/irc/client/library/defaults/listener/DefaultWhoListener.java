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
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.ISupportParameter;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.element.mode.ChannelUserMode;
import org.kitteh.irc.client.library.event.channel.ChannelKickEvent;
import org.kitteh.irc.client.library.event.channel.ChannelPartEvent;
import org.kitteh.irc.client.library.event.channel.ChannelUsersUpdatedEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.client.library.feature.CapabilityManager;
import org.kitteh.irc.client.library.feature.filter.NumericFilter;
import org.kitteh.irc.client.library.util.CIKeyMap;
import org.kitteh.irc.client.library.util.CISet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Default WHO listener, producing events using default classes.
 * <p>
 * When the server supports WHOX, KICL's own channel WHO queries request the
 * fields {@value #WHOX_FIELDS} with the token {@value #WHOX_TOKEN}. Only
 * RPL_WHOSPCRPL (354) replies carrying that token are processed, so WHOX
 * queries sent by the user with other fields or tokens are left alone.
 */
public class DefaultWhoListener extends AbstractDefaultListenerBase {
    /**
     * Token KICL uses for its own WHOX queries. Avoid using this token for
     * your own WHOX queries, or their replies will be parsed by this listener.
     */
    public static final String WHOX_TOKEN = "333";

    /**
     * Fields KICL requests in its own WHOX queries.
     */
    public static final String WHOX_FIELDS = "tcuhsnfar";

    // Parameter counts, including the client's nick as the first parameter
    private static final int WHO_PARAMS = 8; // nick channel user host server nick flags :hopcount realname
    private static final int WHOX_PARAMS = 10; // nick token channel user host server nick flags account :realname

    private final Map<String, List<ServerMessage>> whoMessages;
    // Channels that got RPL_WHOREPLY (352) replies since the last RPL_ENDOFWHO, in case it ends a query for something else
    private final Set<String> channelsSinceLastEnd;

    /**
     * Constructs the listener.
     *
     * @param client client
     */
    public DefaultWhoListener(Client.@NonNull WithManagement client) {
        super(client);
        this.whoMessages = new CIKeyMap<>(client);
        this.channelsSinceLastEnd = new CISet(client);
    }

    /**
     * Gets the WHO command KICL sends to query a channel's users, using WHOX if the server supports it.
     *
     * @param client client
     * @param channel channel to query
     * @return the raw WHO line to send
     */
    public static @NonNull String getChannelWhoCommand(@NonNull Client client, @NonNull String channel) {
        return "WHO " + channel + (client.getServerInfo().hasWhoXSupport() ? (" %" + WHOX_FIELDS + ',' + WHOX_TOKEN) : "");
    }

    @NumericFilter(352) // WHO
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void who(ClientReceiveNumericEvent event) {
        List<String> params = event.getParameters();
        if (params.size() < WHO_PARAMS) {
            this.trackException(event, "WHO response too short");
            return;
        }
        // Trailing parameter is "<hopcount> <realname>"
        String hopAndReal = params.get(7);
        int space = hopAndReal.indexOf(' ');
        String realName = (space < 0) ? "" : hopAndReal.substring(space + 1);
        this.handleReply(event, params.get(1), params.get(2), params.get(3), params.get(4), params.get(5), params.get(6), null, false, realName);
    }

    @NumericFilter(354) // WHOX
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void whox(ClientReceiveNumericEvent event) {
        List<String> params = event.getParameters();
        if ((params.size() < 2) || !WHOX_TOKEN.equals(params.get(1))) {
            return; // Not a reply to our query
        }
        if (params.size() != WHOX_PARAMS) {
            // KICL's own queries are for channels it's in, whose name comes right after the token. Otherwise,
            // this is likely a reply to a user's query with the same token but other fields, or no token.
            // Too many is reported as servers must not add fields that weren't requested, and there's no
            // telling where they were added.
            if ((params.size() > 2) && this.getTracker().isTrackedChannel(params.get(2))) {
                this.trackException(event, (params.size() < WHOX_PARAMS) ? "WHOX response too short" : "WHOX response too long");
            }
            return;
        }
        String account = params.get(8);
        this.handleReply(event, params.get(2), params.get(3), params.get(4), params.get(5), params.get(6), params.get(7), "0".equals(account) ? null : account, true, params.get(9));
    }

    private void handleReply(ClientReceiveNumericEvent event, String channelName, String ident, String host, String server, String nick, String flags, @Nullable String account, boolean hasAccount, String realName) {
        // Checked without a snapshot: replies mark the channel stale, so a snapshot per reply would rebuild
        // the whole channel each time. Also avoids the snapshot re-sending the WHO if it was sent late.
        if (!this.getTracker().isTrackedChannel(channelName)) {
            return; // Server might send other WHO information about non-channels.
        }
        this.getTracker().setChannelListInProgress(channelName);
        if (!(this.getTracker().getActor(nick + '!' + ident + '@' + host) instanceof User user)) {
            this.trackException(event, "WHO response has an invalid nick, user or host");
            return;
        }
        this.getTracker().trackUser(user);
        // An already-tracked user's details may have changed without us seeing it, e.g. no chghost
        if (!user.getUserString().equals(ident)) {
            this.getTracker().trackUserUserStringChange(nick, ident);
        }
        if (!user.getHost().equals(host)) {
            this.getTracker().trackUserHostnameChange(nick, host);
        }
        this.getTracker().setUserServer(nick, server);
        if (hasAccount) {
            this.getTracker().setUserAccount(nick, account);
        }
        this.getTracker().setUserRealName(nick, realName);
        final Set<ChannelUserMode> modes = new HashSet<>();
        final List<ChannelUserMode> channelUserModes = this.getClient().getServerInfo().getChannelUserModes(); // Most powerful first
        // Flags: H (here) or G (gone), then * (oper), prefixes and server-specific flags.
        // The spec puts * right after H/G, but UnrealIRCd sends its own flags (r, s, B, ...) first.
        if (!flags.isEmpty()) {
            char presence = flags.charAt(0);
            if ((presence == 'H') || (presence == 'G')) {
                this.getTracker().setUserAway(nick, presence == 'G');
            }
            if (flags.indexOf('*', 1) < 0) {
                this.getTracker().setUserOperString(nick, null);
            } else if (user.getOperatorInformation().isEmpty()) { // Don't replace details from WHOIS
                this.getTracker().setUserOperString(nick, "*");
            }
            // A WHO reply has all the flags, so the BOT character's absence means not a bot
            this.getClient().getServerInfo().getISupportParameter(ISupportParameter.Bot.NAME, ISupportParameter.Bot.class)
                    .ifPresent(bot -> this.getTracker().setUserBot(nick, flags.indexOf(bot.getMode(), 1) >= 0));
            for (char flag : flags.substring(1).toCharArray()) {
                for (ChannelUserMode mode : channelUserModes) {
                    if (mode.getNickPrefix() == flag) {
                        modes.add(mode);
                        break;
                    }
                }
            }
        }
        if (this.getClient().getCapabilityManager().getCapability(CapabilityManager.Defaults.MULTI_PREFIX).isEmpty()) {
            // Without multi-prefix only the highest prefix is shown, so keep any known lower modes
            int highest = channelUserModes.size();
            for (ChannelUserMode mode : modes) {
                highest = Math.min(highest, indexOf(channelUserModes, mode));
            }
            for (ChannelUserMode mode : this.getTracker().getChannelUserModes(channelName, nick)) {
                if (indexOf(channelUserModes, mode) > highest) {
                    modes.add(mode);
                }
            }
        }
        this.getTracker().trackChannelUser(channelName, user, modes);
        this.whoMessages.computeIfAbsent(channelName, k -> new ArrayList<>()).add(event.getServerMessage());
        if (!hasAccount) { // RPL_WHOREPLY, which could be a reply to any WHO query
            this.channelsSinceLastEnd.add(channelName);
        }
    }

    private static int indexOf(List<ChannelUserMode> modes, ChannelUserMode mode) {
        for (int i = 0; i < modes.size(); i++) {
            if (modes.get(i).getChar() == mode.getChar()) {
                return i;
            }
        }
        return -1;
    }

    private static boolean isWhoReply(ServerMessage message) {
        return (message instanceof ServerMessage.NumericCommandServerMessage numeric) && (numeric.getCommand() == 352);
    }

    // Cleared on RPL_WELCOME rather than ClientConnectionEndedEvent, which fires on the network
    // thread while the input thread may still be processing the old connection's replies. Lines
    // from both connections go through the same input queue, so this runs after the last of them.
    @NumericFilter(1)
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void welcome(ClientReceiveNumericEvent event) {
        this.whoMessages.clear();
        this.channelsSinceLastEnd.clear();
    }

    @Handler(priority = Integer.MAX_VALUE - 1)
    public void part(ChannelPartEvent event) {
        if (this.isSelf(event.getUser().getNick())) {
            this.forgetChannel(event.getChannel().getName());
        }
    }

    @Handler(priority = Integer.MAX_VALUE - 1)
    public void kick(ChannelKickEvent event) {
        if (this.isSelf(event.getTarget().getNick())) {
            this.forgetChannel(event.getChannel().getName());
        }
    }

    // Replies collected for a channel we've left describe its old membership, so don't include them in the ChannelUsersUpdatedEvent after rejoining it.
    private void forgetChannel(String channel) {
        this.whoMessages.remove(channel);
        this.channelsSinceLastEnd.remove(channel);
    }

    @NumericFilter(315) // WHO completed
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void whoComplete(ClientReceiveNumericEvent event) {
        if (event.getParameters().size() < 2) {
            this.trackException(event, "WHO response too short");
            return;
        }
        String mask = event.getParameters().get(1);
        Optional<Channel> whoChannel = this.getTracker().getTrackedChannel(mask);
        if (whoChannel.isEmpty()) {
            this.whoMessages.remove(mask); // Ends the query for a channel we're no longer in
            // End of a query about something other than a tracked channel, such as WHO <nick>. Its
            // RPL_WHOREPLY replies were filed under the channels they named, so drop them rather than
            // leave them to be included in a later ChannelUsersUpdatedEvent. RPL_WHOSPCRPL replies
            // with our token only come from our own channel queries, so they're kept.
            for (String name : this.channelsSinceLastEnd) {
                List<ServerMessage> messages = this.whoMessages.get(name);
                if (messages != null) {
                    messages.removeIf(DefaultWhoListener::isWhoReply);
                    if (messages.isEmpty()) {
                        this.whoMessages.remove(name);
                    }
                }
            }
            this.channelsSinceLastEnd.clear();
            return;
        }
        Channel channel = whoChannel.get();
        this.channelsSinceLastEnd.remove(channel.getName());
        List<ServerMessage> messages = this.whoMessages.remove(channel.getName());
        if (messages == null) {
            if (this.getClient().getServerInfo().hasWhoXSupport()) {
                // With WHOX, our own query always gets token replies (we're in the channel),
                // so this ends someone else's query that we didn't parse.
                return;
            }
            messages = new ArrayList<>();
        }
        this.getTracker().setChannelListReceived(channel.getName());
        messages.add(event.getServerMessage());
        this.fire(new ChannelUsersUpdatedEvent(this.getClient(), messages, channel));
    }
}
