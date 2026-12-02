package org.kitteh.irc.lib.mbassador.listener;

/**
 * The mode in which a message is delivered to a handler.
 *
 * @see Handler#delivery()
 * @author bennidi
 *         Date: 11/16/12
 */
public enum Invoke {
    Synchronously, Asynchronously
}
