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
package org.kitteh.irc.client.library.event.client;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.ServerMessage;
import org.kitteh.irc.client.library.event.abstractbase.ServerMessageEventBase;
import org.kitteh.irc.client.library.util.Sanity;
import org.kitteh.irc.client.library.util.ToStringer;

import java.util.List;
import java.util.Optional;

/**
 * SASL authentication has failed, as reported by one of the numerics in
 * {@link Reason}.
 * <p>
 * Some servers send more than one of these numerics for one attempt, such as
 * 902 followed by 904, in which case this event fires for each.
 *
 * @see SaslSuccessEvent
 */
public class SaslFailureEvent extends ServerMessageEventBase {
    /**
     * Why authentication failed.
     */
    public enum Reason {
        /**
         * 902 ERR_NICKLOCKED: the account is locked or otherwise unavailable.
         */
        NICK_LOCKED(902),
        /**
         * 904 ERR_SASLFAIL: invalid credentials, an unsupported mechanism, or
         * another error not covered by the other reasons.
         */
        FAILED(904),
        /**
         * 905 ERR_SASLTOOLONG: an AUTHENTICATE parameter was longer than 400 bytes.
         */
        TOO_LONG(905),
        /**
         * 906 ERR_SASLABORTED: authentication was aborted, either by the
         * client sending {@code AUTHENTICATE *} or by the server, such as when
         * the client ends capability negotiation early, mid-authentication.
         */
        ABORTED(906),
        /**
         * 907 ERR_SASLALREADY: the client already authenticated with SASL.
         */
        ALREADY_AUTHENTICATED(907);

        private final int numeric;

        Reason(int numeric) {
            this.numeric = numeric;
        }

        /**
         * Gets the numeric the server sends for this reason.
         *
         * @return numeric
         */
        public int getNumeric() {
            return this.numeric;
        }

        /**
         * Gets the reason for a numeric.
         *
         * @param numeric numeric
         * @return reason, if the numeric is one of the reasons
         */
        public static @NonNull Optional<Reason> getByNumeric(int numeric) {
            for (Reason reason : values()) {
                if (reason.numeric == numeric) {
                    return Optional.of(reason);
                }
            }
            return Optional.empty();
        }
    }

    private final Reason reason;
    private final String message;
    private final List<String> availableMechanisms;

    /**
     * Creates the event.
     *
     * @param client the client
     * @param sourceMessage source message
     * @param reason why authentication failed
     * @param message the server's message text, or null if none was sent
     * @param availableMechanisms mechanisms the server listed with RPL_SASLMECHS (908) during this attempt, or empty if none
     */
    public SaslFailureEvent(@NonNull Client client, @NonNull ServerMessage sourceMessage, @NonNull Reason reason, @Nullable String message, @NonNull List<String> availableMechanisms) {
        super(client, sourceMessage);
        this.reason = Sanity.nullCheck(reason, "Reason");
        this.message = (message == null) ? "" : message;
        this.availableMechanisms = List.copyOf(Sanity.nullCheck(availableMechanisms, "Available mechanisms"));
    }

    /**
     * Gets why authentication failed.
     *
     * @return reason
     */
    public @NonNull Reason getReason() {
        return this.reason;
    }

    /**
     * Gets the server's message text, which varies between servers.
     *
     * @return message, or an empty string if none was sent
     */
    public @NonNull String getMessage() {
        return this.message;
    }

    /**
     * Gets the SASL mechanisms the server said it supports, from an
     * RPL_SASLMECHS (908) sent during this attempt. Servers may send 908 when
     * the client requests a mechanism they don't support.
     *
     * @return list of mechanisms, empty if 908 wasn't sent
     */
    public @NonNull List<String> getAvailableMechanisms() {
        return this.availableMechanisms;
    }

    @Override
    protected @NonNull ToStringer toStringer() {
        return super.toStringer().add("reason", this.reason).add("message", this.message).add("availableMechanisms", this.availableMechanisms);
    }
}
