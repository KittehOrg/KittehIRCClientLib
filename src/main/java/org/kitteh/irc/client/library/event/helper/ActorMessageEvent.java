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
package org.kitteh.irc.client.library.event.helper;

import org.kitteh.irc.client.library.element.Actor;
import org.kitteh.irc.client.library.element.User;

/**
 * An event involving a message sent by an actor, not to be confused with an
 * event where an actor happens to have a message along with their action.
 */
public interface ActorMessageEvent<A extends Actor> extends ActorEvent<A>, MessageEvent {
    /**
     * Gets if this message is from a bot (IRCv3 bot-mode): the message has
     * the bot tag, or the actor is a {@link User} known to be a bot.
     * <p>
     * The bot tag is only sent to clients with the message-tags capability,
     * and servers may leave it off some messages, so false means only that
     * neither source says this is a bot.
     *
     * @return true if from a bot
     * @see User#isBot()
     */
    default boolean isFromBot() {
        if (this.getSource().getTag("bot").isPresent()) {
            return true;
        }
        return (this.getActor() instanceof User user) && user.isBot().orElse(false);
    }
}
