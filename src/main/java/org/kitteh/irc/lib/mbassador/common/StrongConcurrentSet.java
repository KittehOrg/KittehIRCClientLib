package org.kitteh.irc.lib.mbassador.common;


import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Iterator;

/**
 * This implementation uses strong references to the elements.
 *
 * @param <T> The type of element in this set
 * @author bennidi
 *         Date: 2/12/12
 */
public class StrongConcurrentSet<T> extends AbstractConcurrentSet<T>{


    public StrongConcurrentSet() {
        super(new HashMap<>());
    }

    public @NonNull Iterator<T> iterator() {
        return new Iterator<>() {

            private ISetEntry<T> current = head;

            public boolean hasNext() {
                return current != null;
            }

            public T next() {
                if (current == null) {
                    return null;
                }
               else {
                    T value = current.getValue();
                    current = current.next();
                    return value;
                }
            }

            public void remove() {
                if (current == null) {
                    return;
                }
                ISetEntry<T> newCurrent = current.next();
                StrongConcurrentSet.this.remove(current.getValue());
                current = newCurrent;
            }
        };
    }

    @Override
    protected Entry<T> createEntry(T value, Entry<T> next) {
        return next != null ? new StrongEntry<>(value, next) : new StrongEntry<>(value);
    }


    public static class StrongEntry<T> extends Entry<T> {

        private final T value;

        private StrongEntry(T value, Entry<T> next) {
            super(next);
            this.value = value;
        }

        private StrongEntry(T value) {
            super();
            this.value = value;
        }

        @Override
        public T getValue() {
            return value;
        }




    }
}
