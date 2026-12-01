package net.vonix.linggangobuffguard;

import java.util.Comparator;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Concurrency-safe replacements for the two mutable statics inside Goety
 * Delight's {@code BuffSystem}.
 *
 * <p>The original code assumes a single thread. On this pack the scheduling
 * entry points ({@code applyBuff}, {@code schedule}) are reached from entity
 * capability attach and NBT deserialize callbacks, which run on asynchronous
 * chunk-loading workers, while {@code onServerTick} drains the same structures
 * from the server tick. {@link PriorityQueue} and the
 * {@link IdentityHashMap}-backed set used to dedupe scheduling are both unsafe
 * under that access pattern.
 *
 * <p>These wrappers keep the exact ordering and identity semantics of the
 * originals but serialise every access. {@link #poll()} additionally discards
 * null slots so a heap left in a torn state cannot turn into a comparator
 * {@link NullPointerException} inside the tick loop.
 */
public final class SafeStructures {

    private SafeStructures() {
    }

    /** Serialised {@link PriorityQueue} that tolerates a torn heap. */
    public static final class SafeBuffQueue<E> extends PriorityQueue<E> {
        public SafeBuffQueue(final Comparator<? super E> comparator) {
            super(comparator);
        }

        @Override
        public synchronized boolean add(final E element) {
            return super.add(element);
        }

        @Override
        public synchronized boolean offer(final E element) {
            return super.offer(element);
        }

        @Override
        public synchronized boolean isEmpty() {
            return super.isEmpty();
        }

        @Override
        public synchronized int size() {
            return super.size();
        }

        @Override
        public synchronized E peek() {
            this.discardNullTops();
            return super.peek();
        }

        @Override
        public synchronized E poll() {
            this.discardNullTops();
            return super.poll();
        }

        @Override
        public synchronized void clear() {
            super.clear();
        }

        @Override
        public synchronized boolean remove(final Object element) {
            return super.remove(element);
        }

        @Override
        public synchronized void forEach(final Consumer<? super E> action) {
            super.forEach(action);
        }

        /**
         * Drops null slots sitting at the heap root. A null root is only
         * reachable when an unsynchronised add published its size before its
         * slot; the comparator would otherwise dereference it and throw.
         */
        private void discardNullTops() {
            while (!super.isEmpty() && super.peek() == null) {
                super.poll();
            }
        }
    }

    /** Serialised, identity-comparing set with the same semantics as the original. */
    public static final class SafeEntitySet<E> {
        private final Set<E> delegate =
                Collections.synchronizedSet(Collections.newSetFromMap(new IdentityHashMap<>()));

        public boolean add(final E element) {
            return this.delegate.add(element);
        }

        public boolean remove(final E element) {
            return this.delegate.remove(element);
        }

        public boolean contains(final E element) {
            return this.delegate.contains(element);
        }

        public void clear() {
            this.delegate.clear();
        }

        public int size() {
            return this.delegate.size();
        }

        /** The value installed into {@code BuffSystem.SCHEDULED_ENTITIES}. */
        public Set<E> asSet() {
            return this.delegate;
        }
    }
}
