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
import org.jspecify.annotations.Nullable;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.MessageTag;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.event.client.ClientAccountChangeEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.event.helper.ServerMessageEvent;
import org.kitteh.irc.client.library.event.user.UserAccountStatusEvent;
import org.kitteh.irc.client.library.feature.CapabilityManager;
import org.kitteh.irc.client.library.feature.filter.CommandFilter;
import org.kitteh.irc.client.library.feature.filter.NumericFilter;

import java.util.Objects;
import java.util.Optional;

/**
 * Default ACCOUNT listener, producing events using default classes.
 */
public class DefaultAccountListener extends AbstractDefaultListenerBase {
    /**
     * Constructs the listener.
     *
     * @param client client
     */
    public DefaultAccountListener(Client.@NonNull WithManagement client) {
        super(client);
    }

    @CommandFilter("ACCOUNT")
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void account(ClientReceiveCommandEvent event) {
        if (event.getParameters().isEmpty()) {
            this.trackException(event, "ACCOUNT message too short");
            return;
        }
        if (!(event.getActor() instanceof User)) {
            this.trackException(event, "ACCOUNT message from something other than a user");
            return;
        }
        String accountParameter = event.getParameters().getFirst();
        String accountName = "*".equals(accountParameter) ? null : accountParameter;
        User user = (User) event.getActor();
        this.fire(new UserAccountStatusEvent(this.getClient(), event.getSource(), user, accountName));
        this.getTracker().setUserAccount(user.getNick(), accountName);
        // account-notify also sends ACCOUNT about the client itself, which may be the only notice (e.g. Ergo's NickServ)
        if (this.getClient().getServerInfo().getCaseMapping().areEqualIgnoringCase(user.getNick(), this.getClient().getNick())) {
            this.setOwnAccount(event, accountName);
        }
    }

    /**
     * Tracks account changes from the account-tag capability's tag. If the
     * capability is enabled, a command from a user without the tag means
     * they aren't logged in. Fires {@link UserAccountStatusEvent} only if a
     * tracked user's account changed.
     *
     * @param event event
     */
    @Handler(priority = Integer.MAX_VALUE)
    public void accountTag(ClientReceiveCommandEvent event) {
        if (!(event.getActor() instanceof User user)) {
            return;
        }
        // Handled above
        if ("ACCOUNT".equalsIgnoreCase(event.getCommand())) {
            return;
        }
        ServerMessage message = event.getServerMessage();
        // Batched messages (e.g. chathistory) may be replayed with old tags
        if (message.getTag(CapabilityManager.Defaults.BATCH).isPresent()) {
            return;
        }
        if (this.getClient().getCapabilityManager().getCapability(CapabilityManager.Defaults.ACCOUNT_TAG).isEmpty()) {
            return;
        }
        Optional<User> tracked = this.getTracker().getTrackedUser(user.getNick());
        if (tracked.isEmpty()) {
            return;
        }
        String account = message.getTag("account").flatMap(MessageTag::getValue).orElse(null);
        if (!Objects.equals(tracked.get().getAccount().orElse(null), account)) {
            this.fire(new UserAccountStatusEvent(this.getClient(), event.getSource(), tracked.get(), account));
            this.getTracker().setUserAccount(user.getNick(), account);
        }
    }

    /**
     * Tracks the client's own account from RPL_LOGGEDIN and RPL_LOGGEDOUT.
     * An ACCOUNT message about the client does the same.
     *
     * @param event event
     */
    @NumericFilter(900) // LOGGEDIN: <nick> <nick>!<user>@<host> <account> :You are now logged in as <account>
    @NumericFilter(901) // LOGGEDOUT: <nick> <nick>!<user>@<host> :You are now logged out
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void loggedInOut(ClientReceiveNumericEvent event) {
        String account = null;
        if (event.getNumeric() == 900) {
            if (event.getParameters().size() < 3) {
                this.trackException(event, "RPL_LOGGEDIN message too short");
                return;
            }
            account = event.getParameters().get(2);
        }
        this.getTracker().setUserAccount(this.getClient().getNick(), account);
        this.setOwnAccount(event, account);
    }

    private void setOwnAccount(@NonNull ServerMessageEvent event, @Nullable String account) {
        String previous = this.getClient().getAccount().orElse(null);
        this.getClient().setAccount(account);
        if (!Objects.equals(previous, account)) {
            this.fire(new ClientAccountChangeEvent(this.getClient(), event.getSource(), account));
        }
    }
}
