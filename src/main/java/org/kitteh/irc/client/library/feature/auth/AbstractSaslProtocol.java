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
package org.kitteh.irc.client.library.feature.auth;

import org.jspecify.annotations.NonNull;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.command.CapabilityRequestCommand;
import org.kitteh.irc.client.library.element.CapabilityState;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesAcknowledgedEvent;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesNewSupportedEvent;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesRejectedEvent;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesSupportedListEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.event.helper.CapabilityNegotiationResponseEvent;
import org.kitteh.irc.lib.mbassador.listener.Handler;
import org.kitteh.irc.client.library.feature.CapabilityManager;
import org.kitteh.irc.client.library.feature.auth.element.EventListening;
import org.kitteh.irc.client.library.feature.filter.CommandFilter;
import org.kitteh.irc.client.library.feature.filter.NumericFilter;
import org.kitteh.irc.client.library.util.Sanity;
import org.kitteh.irc.client.library.util.ToStringer;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * SASL authentication. Automatically attempts auth during connection,
 * and optionally when SASL is newly advertised later.
 *
 * @see #setReauthenticateOnNew(boolean)
 */
public abstract class AbstractSaslProtocol extends AbstractAuthProtocol implements EventListening {
    protected class Listener {
        /**
         * Constructs the listener.
         */
        protected Listener() {
        }

        @Handler(priority = 1)
        public void capList(CapabilitiesSupportedListEvent event) {
            if (event.isNegotiating() && !AbstractSaslProtocol.this.authenticating) {
                if (!AbstractSaslProtocol.this.isOurMechanismSupported(event.getSupportedCapabilities())) {
                    return;
                }
                AbstractSaslProtocol.this.requestSasl();
                event.setEndingNegotiation(false);
                AbstractSaslProtocol.this.authenticating = true;
            }
        }

        @Handler(priority = 1)
        public void capNew(CapabilitiesNewSupportedEvent event) {
            if (event.isNegotiating() || !AbstractSaslProtocol.this.reauthenticateOnNew) {
                return;
            }
            if (!AbstractSaslProtocol.this.isOurMechanismSupported(event.getNewCapabilities())) {
                return;
            }
            if (AbstractSaslProtocol.this.getClient().getCapabilityManager().getCapability(CapabilityManager.Defaults.SASL).isPresent()) {
                // Already enabled (e.g. NEW with changed mechanisms), so no REQ needed
                AbstractSaslProtocol.this.startAuthentication();
            } else {
                AbstractSaslProtocol.this.requestSasl();
            }
        }

        @Handler(priority = 1)
        public void capAck(CapabilitiesAcknowledgedEvent event) {
            // Only act on our own request, not e.g. a CAP REQ sent by the user
            if (AbstractSaslProtocol.this.requested && AbstractSaslProtocol.this.containsSasl(event.getAcknowledgedCapabilities())) {
                AbstractSaslProtocol.this.requested = false;
                AbstractSaslProtocol.this.startAuthentication();
            }
        }

        @Handler(priority = 1)
        public void capNak(CapabilitiesRejectedEvent event) {
            if (AbstractSaslProtocol.this.containsSasl(event.getRejectedCapabilitiesRequest())) {
                AbstractSaslProtocol.this.requested = false;
                AbstractSaslProtocol.this.authenticating = false;
            }
        }

        @Handler
        public void capEndable(CapabilityNegotiationResponseEvent event) {
            if (AbstractSaslProtocol.this.authenticating) {
                event.setEndingNegotiation(false);
            }
        }

        @CommandFilter("AUTHENTICATE")
        @Handler
        public void authenticate(ClientReceiveCommandEvent event) {
            if (!event.getParameters().isEmpty()) {
                AbstractSaslProtocol.this.sendAuthenticateResponse(Base64.getEncoder().encodeToString(AbstractSaslProtocol.this.getAuthLine().getBytes(StandardCharsets.UTF_8)));
            }
        }

        /*
        @NumericFilter(900)
        @Handler
        public void loggedIn(ClientReceiveNumericEvent event) {
            // The account is stored by the default account listener, see Client#getAccount()
        }
        */

        @NumericFilter(903)
        @Handler
        public void success(ClientReceiveNumericEvent event) {
            this.finish();
        }

        @NumericFilter(902)
        @NumericFilter(904)
        @NumericFilter(905)
        @NumericFilter(906)
        @NumericFilter(907)
        @Handler
        public void fail(ClientReceiveNumericEvent event) {
            this.finish();
        }

        private void finish() {
            // Only set while holding up registration-time negotiation, so skip if not (or if already finished, e.g. 902 then 904)
            if (!AbstractSaslProtocol.this.authenticating) {
                return;
            }
            AbstractSaslProtocol.this.authenticating = false;
            Client client = AbstractSaslProtocol.this.getClient();
            client.sendRawLineImmediately("CAP END"); // TODO event decision
            if (client instanceof Client.WithManagement managed) {
                managed.getCapabilityManager().endNegotiation();
            }
        }

        @Override
        public @NonNull String toString() {
            return new ToStringer(this).toString();
        }
    }

    private Listener listener;
    private final String saslType;
    private volatile boolean authenticating = false;
    private volatile boolean requested = false;
    private volatile boolean reauthenticateOnNew = false;

    /**
     * Creates an instance.
     *
     * @param client client
     * @param saslType type of SASL auth
     */
    protected AbstractSaslProtocol(@NonNull Client client, @NonNull String saslType) {
        super(client);
        this.saslType = Sanity.nullCheck(saslType, "SASL type");
    }

    /**
     * Sets whether to authenticate when the server newly advertises SASL
     * (CAP NEW, with cap-notify) after registration, such as when services
     * reconnect. Off by default, since logging in mid-session can change
     * what applies to the client (e.g. account-based modes or hosts).
     * Authentication during registration is unaffected.
     *
     * @param reauthenticateOnNew true to authenticate on CAP NEW
     */
    public void setReauthenticateOnNew(boolean reauthenticateOnNew) {
        this.reauthenticateOnNew = reauthenticateOnNew;
    }

    /**
     * Gets whether this authenticates when the server newly advertises
     * SASL after registration.
     *
     * @return true if authenticating on CAP NEW
     * @see #setReauthenticateOnNew(boolean)
     */
    public boolean isReauthenticateOnNew() {
        return this.reauthenticateOnNew;
    }

    private void requestSasl() {
        this.requested = true;
        new CapabilityRequestCommand(this.getClient()).enable(CapabilityManager.Defaults.SASL).execute();
    }

    private boolean containsSasl(@NonNull List<CapabilityState> states) {
        return states.stream().anyMatch(c -> c.getName().equalsIgnoreCase(CapabilityManager.Defaults.SASL));
    }

    private boolean isOurMechanismSupported(@NonNull List<CapabilityState> states) {
        // No value means mechanisms aren't listed, so try anyway
        return states.stream().filter(c -> c.getName().equalsIgnoreCase(CapabilityManager.Defaults.SASL))
                .findFirst()
                .map(capabilityState -> capabilityState.getValue().map(value -> Arrays.stream(value.split(",")).anyMatch(mechanism -> mechanism.equalsIgnoreCase(this.saslType))).orElse(true))
                .orElse(false);
    }

    @Override
    protected final @NonNull String getAuthentication() {
        return "AUTHENTICATE " + this.saslType;
    }

    @Override
    public @NonNull Object getEventListener() {
        return (this.listener == null) ? (this.listener = new Listener()) : this.listener;
    }

    /**
     * Gets the info to base64 encode in the first AUTHENTICATE message.
     *
     * @return value to encode
     */
    protected abstract @NonNull String getAuthLine();

    /**
     * Sends a base64-encoded response to the server, split into
     * AUTHENTICATE lines of at most 400 bytes, with {@code +} for an
     * empty response or after a final chunk of exactly 400 bytes.
     *
     * @param base64 base64-encoded response
     */
    protected void sendAuthenticateResponse(@NonNull String base64) {
        int index = 0;
        while ((base64.length() - index) >= 400) {
            this.getClient().sendRawLineImmediately("AUTHENTICATE " + base64.substring(index, index + 400));
            index += 400;
        }
        this.getClient().sendRawLineImmediately("AUTHENTICATE " + ((index == base64.length()) ? "+" : base64.substring(index)));
    }

    @Override
    protected void toString(final ToStringer stringer) {
        stringer.add("type", this.saslType);
    }
}
