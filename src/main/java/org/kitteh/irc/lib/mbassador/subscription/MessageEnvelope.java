package org.kitteh.irc.lib.mbassador.subscription;

/**
 * A message envelope is used to wrap messages of arbitrary type such that a handler
 * may receive messages of different types.
 *
 * @author bennidi
 *         Date: 12/12/12
 */
public class MessageEnvelope {

    // Internal state
    private final Object message;

    public MessageEnvelope(Object message) {
        this.message = message;
    }

    @SuppressWarnings("unchecked") // Caller names the message type; an envelope holds any of the handler's message types
    public <T> T getMessage() {
        return (T) message;
    }
}
