package org.kitteh.irc.lib.mbassador.common;

/**
 * An entry of an {@link AbstractConcurrentSet}, linked to the next entry of the set.
 *
 * @param <T> The type of element held by the entry
 * @author bennidi
 *         Date: 3/29/13
 */
public interface ISetEntry<T> {

    T getValue();

    // not thread-safe! must be synchronized in enclosing context
    void remove();

    ISetEntry<T> next();

    void clear();
}
