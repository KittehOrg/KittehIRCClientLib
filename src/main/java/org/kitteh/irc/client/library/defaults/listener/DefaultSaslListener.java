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
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.event.client.SaslFailureEvent;
import org.kitteh.irc.client.library.event.client.SaslSuccessEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.client.library.feature.filter.NumericFilter;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Default SASL result listener, producing events using default classes.
 * <p>
 * Reports the outcome of SASL authentication whichever way it was started,
 * whether by an {@link org.kitteh.irc.client.library.feature.auth.AbstractSaslProtocol}
 * or by AUTHENTICATE lines sent directly.
 *
 * @see SaslSuccessEvent
 * @see SaslFailureEvent
 */
public class DefaultSaslListener extends AbstractDefaultListenerBase {
    private List<String> mechanisms = List.of();

    /**
     * Constructs the listener.
     *
     * @param client client
     */
    public DefaultSaslListener(Client.@NonNull WithManagement client) {
        super(client);
    }

    @NumericFilter(908) // RPL_SASLMECHS: <nick> <mechanisms> :are available SASL mechanisms
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void mechanisms(ClientReceiveNumericEvent event) {
        if (event.getParameters().size() < 2) {
            this.trackException(event, "RPL_SASLMECHS message too short");
            return;
        }
        this.mechanisms = Arrays.stream(event.getParameters().get(1).split(",")).filter(mechanism -> !mechanism.isEmpty()).toList();
    }

    @NumericFilter(903) // RPL_SASLSUCCESS: <nick> :SASL authentication successful
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void success(ClientReceiveNumericEvent event) {
        this.mechanisms = List.of();
        this.fire(new SaslSuccessEvent(this.getClient(), event.getSource(), this.getMessage(event)));
    }

    @NumericFilter(902)
    @NumericFilter(904)
    @NumericFilter(905)
    @NumericFilter(906)
    @NumericFilter(907)
    @Handler(priority = Integer.MAX_VALUE - 1)
    public void failure(ClientReceiveNumericEvent event) {
        Optional<SaslFailureEvent.Reason> reason = SaslFailureEvent.Reason.getByNumeric(event.getNumeric());
        if (reason.isEmpty()) {
            return;
        }
        List<String> available = this.mechanisms;
        this.mechanisms = List.of();
        this.fire(new SaslFailureEvent(this.getClient(), event.getSource(), reason.get(), this.getMessage(event), available));
    }

    private String getMessage(ClientReceiveNumericEvent event) {
        List<String> parameters = event.getParameters();
        return (parameters.size() > 1) ? parameters.getLast() : null;
    }
}
