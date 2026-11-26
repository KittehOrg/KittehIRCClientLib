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
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.event.abstractbase.ChannelMultipleMessageEventBase;
import org.kitteh.irc.client.library.event.helper.ChannelEvent;
import org.kitteh.irc.client.library.feature.CapabilityManager;

import java.util.List;

/**
 * Called after completion of a NAMES command, or after joining a channel.
 * <p>
 * When the {@value CapabilityManager.Defaults#NO_IMPLICIT_NAMES} capability
 * is enabled, the server doesn't send NAMES after joining, so this isn't
 * called on join unless KICL sent NAMES itself (only when channel
 * information isn't queried with WHO). For the user list being ready after
 * joining, {@link ChannelUsersUpdatedEvent} is fired when the WHO completes.
 */
public class ChannelNamesUpdatedEvent extends ChannelMultipleMessageEventBase implements ChannelEvent {
    /**
     * Constructs the event.
     *
     * @param client client for which this is occurring
     * @param sourceMessages source messages
     * @param channel channel with the updated users list
     */
    public ChannelNamesUpdatedEvent(@NonNull Client client, @NonNull List<ServerMessage> sourceMessages, @NonNull Channel channel) {
        super(client, sourceMessages, channel);
    }
}
