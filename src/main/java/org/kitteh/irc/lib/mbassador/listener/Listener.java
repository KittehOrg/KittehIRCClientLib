package org.kitteh.irc.lib.mbassador.listener;

import java.lang.annotation.*;

/**
 * Configure how the listener is referenced in the event bus.
 * The bus will use either strong or weak references to its registered listeners,
 * depending on which {@link References reference type} is set.
 *
 * @author bennidi
 */
@Retention(value = RetentionPolicy.RUNTIME)
@Target(value = {ElementType.TYPE, ElementType.ANNOTATION_TYPE})
@Inherited
public @interface Listener {

    /**
     * By default, MBassador uses {@link java.lang.ref.WeakReference}. It is possible to use
     * strong instead.
     *
     * @return The reference type
     */
    References references() default References.Weak;

}
