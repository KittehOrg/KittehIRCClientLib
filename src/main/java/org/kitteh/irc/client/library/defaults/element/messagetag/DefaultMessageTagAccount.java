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
package org.kitteh.irc.client.library.defaults.element.messagetag;

import org.jspecify.annotations.NonNull;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.MessageTag;
import org.kitteh.irc.client.library.feature.MessageTagManager;
import org.kitteh.irc.client.library.util.TriFunction;

import java.util.Objects;

/**
 * Default implementation of {@link Account}.
 */
public class DefaultMessageTagAccount extends MessageTagManager.DefaultMessageTag implements MessageTag.Account {
    /**
     * Function to create this message tag.
     */
    public static final TriFunction<Client, String, String, DefaultMessageTagAccount> FUNCTION = (client, name, value) -> (value == null) ? null : new DefaultMessageTagAccount(name, value);

    private final String account;

    private DefaultMessageTagAccount(@NonNull String name, @NonNull String value) {
        super(name, value);
        this.account = value;
    }

    @Override
    public @NonNull String getAccount() {
        return this.account;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof MessageTag.Account && this.account.equals(((MessageTag.Account) o).getAccount());
    }

    @Override
    public int hashCode() {
        return Objects.hash("Account", this.account);
    }
}
