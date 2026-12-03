package org.kitteh.irc.lib.mbassador.dispatch;

import org.kitteh.irc.lib.mbassador.bus.MessagePublication;
import org.kitteh.irc.lib.mbassador.listener.IMessageFilter;

/**
 * A dispatcher that implements message filtering based on the filter configuration
 * of the associated message handler. It will delegate message delivery to another
 * message dispatcher after having performed the filtering logic.
 *
 * @author bennidi
 *         Date: 11/23/12
 */
public final class FilteredMessageDispatcher extends DelegatingMessageDispatcher {

    private final IMessageFilter<?>[] filter;

    public FilteredMessageDispatcher(IMessageDispatcher dispatcher) {
        super(dispatcher);
        this.filter = dispatcher.getContext().getHandler().getFilter();
    }

    private boolean passesFilter(Object message) {

        if (filter == null) {
            return true;
        } else {
            for (IMessageFilter<?> aFilter : filter) {
                if (!accepts(aFilter, message)) {
                    return false;
                }
            }
            return true;
        }
    }


    // A filter is expected to be declared for the handler's message type; a mismatch fails inside the filter, as before
    @SuppressWarnings("unchecked")
    private boolean accepts(IMessageFilter<?> aFilter, Object message) {
        return ((IMessageFilter<Object>) aFilter).accepts(message, getContext());
    }

    @Override
    public void dispatch(MessagePublication publication, Object message, Iterable<?> listeners){
        if (passesFilter(message)) {
            getDelegate().dispatch(publication, message, listeners);
        }
    }

}
