package org.kitteh.irc.lib.mbassador.bus.publication;

import org.kitteh.irc.lib.mbassador.bus.MBassador;
import org.kitteh.irc.lib.mbassador.bus.IMessagePublication;

import java.util.concurrent.TimeUnit;

/**
 * This post command provides access to standard synchronous and asynchronous dispatch
 *
 * @param <T> The type of message being published
 * @author bennidi
 *         Date: 11/12/12
 */
public class SyncAsyncPostCommand<T> implements ISyncAsyncPublicationCommand {

    private final T message;
    private final MBassador<T> mBassador;

    public SyncAsyncPostCommand(MBassador<T> mBassador, T message) {
        this.mBassador = mBassador;
        this.message = message;
    }

    @Override
    public IMessagePublication now() {
        return mBassador.publish(message);
    }

    @Override
    public IMessagePublication asynchronously() {
        return mBassador.publishAsync(message);
    }

    @Override
    public IMessagePublication asynchronously(long timeout, TimeUnit unit) {
        return mBassador.publishAsync(message, timeout, unit);
    }
}
