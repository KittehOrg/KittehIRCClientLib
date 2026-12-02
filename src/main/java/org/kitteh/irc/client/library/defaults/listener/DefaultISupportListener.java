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
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.event.client.ISupportParameterEvent;
import org.kitteh.irc.client.library.event.client.ISupportParameterRemovedEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.client.library.feature.filter.NumericFilter;

/**
 * Default ISUPPORT listener, producing events using default classes.
 */
public class DefaultISupportListener extends AbstractDefaultListenerBase {
    /**
     * Constructs the listener.
     *
     * @param client client
     */
    public DefaultISupportListener(Client.@NonNull WithManagement client) {
        super(client);
    }

    @NumericFilter(5)
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void iSupport(ClientReceiveNumericEvent event) {
        for (int i = 1; i < event.getParameters().size(); i++) {
            if ((i == event.getParameters().size() - 1) && event.getParameters().get(i).contains(" ")) {
                continue;
            }
            String token = event.getParameters().get(i);
            if (!token.isEmpty() && (token.charAt(0) == '-')) {
                if ((token.length() == 1) || (token.indexOf('=') > -1)) {
                    this.trackException(event, "Invalid ISUPPORT negation: " + token);
                    continue;
                }
                this.getClient().getServerInfo().removeISupportParameter(token.substring(1))
                        .ifPresent(removed -> this.fire(new ISupportParameterRemovedEvent(this.getClient(), event.getSource(), removed)));
                continue;
            }
            ISupportParameter parameter = this.getClient().getISupportManager().createParameter(token);
            this.getClient().getServerInfo().addISupportParameter(parameter);
            this.fire(new ISupportParameterEvent(this.getClient(), event.getSource(), parameter));
        }
    }
}
