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
import org.kitteh.irc.lib.mbassador.listener.IMessageFilter;
import org.kitteh.irc.lib.mbassador.subscription.SubscriptionContext;

import java.lang.annotation.Annotation;

/**
 * Helper for processing stackable filter annotations, accepting if any annotation accepts.
 *
 * @param <Event> event type
 * @param <A>     annotation type
 */
public interface MultiFilter<Event, A extends Annotation> extends IMessageFilter<Event> {
    /**
     * Gets if this event should be accepted based on annotations.
     *
     * @param event       the event
     * @param annotation the annotation
     * @return true if the event continues
     */
    boolean accepts(@NonNull Event event, @NonNull A annotation);

    /**
     * Gets the annotation type.
     *
     * @return the annotation type
     */
    @NonNull Class<A> getAnnotationType();

    @Override
    default boolean accepts(Event event, SubscriptionContext context) {
        for (A annotation : context.getHandler().getMethod().getAnnotationsByType(this.getAnnotationType())) {
            if (this.accepts(event, annotation)) {
                return true;
            }
        }
        return false;
    }
}
