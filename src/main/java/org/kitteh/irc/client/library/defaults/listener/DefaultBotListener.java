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
import org.kitteh.irc.client.library.element.ISupportParameter;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.event.client.ClientNegotiationCompleteEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.event.client.ISupportParameterEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.client.library.feature.CapabilityManager;
import org.kitteh.irc.client.library.feature.filter.NumericFilter;

import java.util.Optional;

/**
 * Default IRCv3 bot-mode listener. Sets the client's own bot mode if
 * requested via {@link Client.Builder#bot(boolean)}, and marks tracked users
 * as bots from the bot message tag.
 */
public class DefaultBotListener extends AbstractDefaultListenerBase {
    private boolean negotiated;
    private boolean modeSent;

    /**
     * Constructs the listener.
     *
     * @param client client
     */
    public DefaultBotListener(Client.@NonNull WithManagement client) {
        super(client);
    }

    // Reset on RPL_WELCOME, in order with the new connection's lines
    @NumericFilter(1)
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void welcome(ClientReceiveNumericEvent event) {
        this.negotiated = false;
        this.modeSent = false;
    }

    @Handler(priority = Integer.MAX_VALUE - 1)
    public void negotiationComplete(ClientNegotiationCompleteEvent event) {
        this.negotiated = true;
        this.setBotMode();
    }

    // BOT may first be advertised after registration (e.g. a later 005)
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void iSupport(ISupportParameterEvent event) {
        if (this.negotiated && (event.getParameter() instanceof ISupportParameter.Bot)) {
            this.setBotMode();
        }
    }

    private void setBotMode() {
        if (this.modeSent || !this.getClient().isBotModeRequested()) {
            return;
        }
        Optional<ISupportParameter.Bot> bot = this.getClient().getServerInfo().getISupportParameter(ISupportParameter.Bot.NAME, ISupportParameter.Bot.class);
        if (bot.isPresent()) {
            this.modeSent = true;
            this.getClient().sendRawLine("MODE " + this.getClient().getNick() + " +" + bot.get().getMode());
        }
    }

    /**
     * Marks a tracked user as a bot if their command has the bot tag. A
     * missing tag doesn't mean they're not a bot, as servers aren't required
     * to send it on everything. A JOIN from a user who isn't tracked yet is
     * handled by {@link DefaultJoinListener}, once it has tracked them.
     *
     * @param event event
     */
    @Handler(priority = Integer.MAX_VALUE)
    public void botTag(ClientReceiveCommandEvent event) {
        if (!(event.getActor() instanceof User user)) {
            return;
        }
        ServerMessage message = event.getServerMessage();
        // Batched messages (e.g. chathistory) may be replayed from before a change
        if (message.getTag(CapabilityManager.Defaults.BATCH).isPresent()) {
            return;
        }
        if (message.getTag("bot").isPresent()) {
            this.getTracker().setUserBot(user.getNick(), true);
        }
    }
}
