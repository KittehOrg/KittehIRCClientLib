package org.kitteh.irc.lib.mbassador.common;

/**
 * A predicate that tests objects of a given type.
 *
 * @param <T> The type of object tested
 * @author bennidi
 *         Date: 10/22/12
 */
public interface IPredicate<T> {

    boolean apply(T target);
}
