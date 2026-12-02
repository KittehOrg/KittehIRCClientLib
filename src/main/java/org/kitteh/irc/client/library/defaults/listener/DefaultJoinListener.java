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
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.event.channel.ChannelJoinEvent;
import org.kitteh.irc.client.library.event.channel.RequestedChannelJoinCompleteEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.client.library.feature.CapabilityManager;
import org.kitteh.irc.client.library.feature.filter.CommandFilter;

import java.util.HashSet;
import java.util.Optional;

/**
 * Default JOIN listener, producing events using default classes.
 */
public class DefaultJoinListener extends AbstractDefaultListenerBase {
    /**
     * Constructs the listener.
     *
     * @param client client
     */
    public DefaultJoinListener(Client.@NonNull WithManagement client) {
        super(client);
    }

    @CommandFilter("JOIN")
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void join(ClientReceiveCommandEvent event) {
        if (event.getParameters().isEmpty()) {
            this.trackException(event, "JOIN message too short");
            return;
        }
        String channelName = event.getParameters().getFirst();
        if (!this.getClient().getServerInfo().isValidChannelFromServer(channelName)) {
            this.trackException(event, "JOIN message sent for invalid channel name");
            return;
        }
        if (!(event.getActor() instanceof User user)) {
            this.trackException(event, "JOIN message sent for non-user");
            return;
        }
        boolean newUser = this.getTracker().getTrackedUser(user.getNick()).isEmpty();
        this.getTracker().trackChannel(channelName);
        Channel channel = this.getTracker().getTrackedChannel(channelName).get();
        this.getTracker().trackChannelUser(channelName, user, new HashSet<>());
        boolean updated = false;
        // With away-notify, an AWAY follows the JOIN of a user who is away, so no AWAY means not away.
        // Not sent for ourselves, whose status comes from RPL_UNAWAY/RPL_NOWAWAY or WHO.
        if (newUser && !this.isSelf(user.getNick()) &&
                this.getClient().getCapabilityManager().getCapability(CapabilityManager.Defaults.AWAY_NOTIFY).isPresent()) {
            this.getTracker().setUserAway(user.getNick(), false);
            updated = true;
        }
        if (event.getParameters().size() > 2) {
            String account = event.getParameters().get(1);
            this.getTracker().setUserAccount(user.getNick(), "*".equals(account) ? null : account); // * means not logged in
            this.getTracker().setUserRealName(user.getNick(), event.getParameters().get(2));
            updated = true;
        }
        // The bot listener handles the bot tag before this, when a newly joined user isn't tracked yet
        ServerMessage message = event.getServerMessage();
        if (message.getTag("bot").isPresent() && message.getTag(CapabilityManager.Defaults.BATCH).isEmpty()) {
            this.getTracker().setUserBot(user.getNick(), true);
            updated = true;
        }
        if (updated) {
            // We've updated the user, so let's update the snapshot we have.
            Optional<User> u = this.getTracker().getTrackedUser(user.getNick());
            if (u.isPresent()) { // Just in case something goes funny, let's not murder the event and instead just sacrifice some info
                user = u.get();
            }
        }
        ChannelJoinEvent joinEvent = null;
        if (this.isSelf(user.getNick())) {
            this.getClient().resolvePendingJoin(channelName);
            if (this.getClient().getActorTracker().shouldQueryChannelInformation()) {
                this.getClient().sendRawLine("MODE " + channelName);
                this.getClient().sendRawLine(DefaultWhoListener.getChannelWhoCommand(this.getClient(), channelName));
            } else if (this.getClient().getCapabilityManager().getCapability(CapabilityManager.Defaults.NO_IMPLICIT_NAMES).isPresent()) {
                // Not querying with WHO, so ask for the NAMES reply the server no longer sends on its own
                this.getClient().sendRawLine("NAMES " + channelName);
            }
            if (this.getClient().getIntendedChannels().contains(channelName)) {
                joinEvent = new RequestedChannelJoinCompleteEvent(this.getClient(), event.getSource(), channel, user);
            }
        }
        if (joinEvent == null) {
            joinEvent = new ChannelJoinEvent(this.getClient(), event.getSource(), channel, user);
        }
        this.fire(joinEvent);
    }
}
