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
import org.kitteh.irc.client.library.util.ToStringer;

/**
 * SASL authentication has succeeded, as reported by RPL_SASLSUCCESS (903).
 * <p>
 * The account logged into is reported separately by RPL_LOGGEDIN (900),
 * which servers send before 903, as a {@link ClientAccountChangeEvent} and
 * updates {@link Client#getAccount()}.
 *
 * @see SaslFailureEvent
 */
public class SaslSuccessEvent extends ServerMessageEventBase {
    private final String message;

    /**
     * Creates the event.
     *
     * @param client the client
     * @param sourceMessage source message
     * @param message the server's message text, or null if none was sent
     */
    public SaslSuccessEvent(@NonNull Client client, @NonNull ServerMessage sourceMessage, @Nullable String message) {
        super(client, sourceMessage);
        this.message = (message == null) ? "" : message;
    }

    /**
     * Gets the server's message text.
     *
     * @return message, or an empty string if none was sent
     */
    public @NonNull String getMessage() {
        return this.message;
    }

    @Override
    protected @NonNull ToStringer toStringer() {
        return super.toStringer().add("message", this.message);
    }
}
