package org.kitteh.irc.lib.mbassador.bus.common;

/**
 * A wrapped event is created when various conditions are matched (these depend on the concrete
 * (sub)type of wrapped event).
 *
 * @author bennidi
 *         Date: 3/1/13
 */
public abstract class PublicationEvent {

    private final Object relatedMessage;

    public PublicationEvent(Object message) {
        this.relatedMessage = message;
    }

    public Object getMessage() {
        return relatedMessage;
    }
}
