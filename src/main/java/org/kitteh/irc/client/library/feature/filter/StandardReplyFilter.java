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
package org.kitteh.irc.client.library.feature.filter;

import org.jspecify.annotations.NonNull;
import org.kitteh.irc.client.library.event.client.StandardReplyEvent;
import org.kitteh.irc.lib.mbassador.listener.Filter;
import org.kitteh.irc.lib.mbassador.listener.IMessageFilter;
import org.kitteh.irc.lib.mbassador.subscription.SubscriptionContext;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Indicates a specific reply to listen to for the {@link StandardReplyEvent}. This annotation can be repeated.
 */
@Filter(StandardReplyFilter.Processor.class)
@Repeatable(StandardReplyFilter.Replies.class)
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface StandardReplyFilter {
    /**
     * Processes this annotation-based filter.
     */
    class Processor implements FilterProcessor<StandardReplyEvent, StandardReplyFilter>, IMessageFilter<StandardReplyEvent> {
        /**
         * Constructs the processor.
         */
        public Processor() {
        }

        @Override
        public boolean accepts(@NonNull StandardReplyEvent event, @NonNull StandardReplyFilter[] replyFilters) {
            for (StandardReplyFilter filter : replyFilters) {
                if ((filter.type().isBlank() || filter.type().equalsIgnoreCase(event.getType().name())) &&
                        (filter.command().isBlank() || filter.command().equalsIgnoreCase(event.getCommand())) &&
                        (filter.code().isBlank() || filter.code().equalsIgnoreCase(event.getCode()))) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean accepts(StandardReplyEvent event, SubscriptionContext context) {
            return this.accepts(event, context.getHandler().getMethod().getAnnotationsByType(StandardReplyFilter.class));
        }
    }

    /**
     * This is an annotation for storing repeated StandardReplyFilter annotations.
     * Just use the StandardReplyFilter annotation instead, multiple times!
     */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    @interface Replies {
        /**
         * Gets the stored annotations.
         *
         * @return stored annotations
         */
        @NonNull StandardReplyFilter[] value();
    }

    /**
     * The command to listen to. Blank (the default) matches any command.
     *
     * @return the command
     */
    @NonNull String command() default "";

    /**
     * The code to listen to. Blank (the default) matches any code.
     *
     * @return the code
     */
    @NonNull String code() default "";

    /**
     * The type to listen to. Blank (the default) matches any type.
     *
     * @return the type
     * @see StandardReplyEvent.Type
     */
    @NonNull String type() default "";
}
