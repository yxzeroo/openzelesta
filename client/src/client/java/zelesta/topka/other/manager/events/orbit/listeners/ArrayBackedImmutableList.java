package zelesta.topka.other.manager.events.orbit.listeners;

import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.NoSuchElementException;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class ArrayBackedImmutableList<T> implements List<T> {
    private final T[] elements;

    public ArrayBackedImmutableList(T[] objectArray) {
        this.elements = objectArray;
    }

    public ArrayBackedImmutableList(Collection<T> values) {
        this((T[])values.toArray());
    }

    public static <T> ArrayBackedImmutableList<T> copy(T[] values) {
        return new ArrayBackedImmutableList<>(Arrays.copyOf(values, values.length));
    }

    @Override
    public int size() {
        return this.elements.length;
    }

    @Override
    public boolean isEmpty() {
        return this.elements.length == 0;
    }

    @Override
    public boolean contains(Object object) {
        for (Object object2 : this.elements) {
            if (object == object2) {
                return true;
            }
        }

        return false;
    }

    @Override
    public Iterator<T> iterator() {
        return new ArrayBackedIterator<>(this.elements, 0);
    }

    @Override
    public Object[] toArray() {
        return Arrays.copyOf(this.elements, this.elements.length);
    }

    @Override
    public <T1> T1[] toArray(T1[] values) {
        return (T1[])this.toArray();
    }

    @Override
    public boolean add(T value) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean remove(Object object) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean containsAll(Collection<?> bounds) {
        for (Object bound : bounds) {
            if (!this.contains(bound)) {
                return false;
            }
        }

        return true;
    }

    @Override
    public boolean addAll(Collection<? extends T> bounds) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean addAll(int i, Collection<? extends T> bounds) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean removeAll(Collection<?> bounds) {
        throw new UnsupportedOperationException();
    }

    @Override
    public boolean retainAll(Collection<?> bounds) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void clear() {
        throw new UnsupportedOperationException();
    }

    @Override
    public T get(int i) {
        return this.elements[i];
    }

    @Override
    public T set(int i, T value) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void add(int i, T value) {
        throw new UnsupportedOperationException();
    }

    @Override
    public T remove(int i) {
        throw new UnsupportedOperationException();
    }

    @Override
    public int indexOf(Object object) {
        for (int i = 0; i < this.elements.length; i++) {
            if (object == this.elements[i]) {
                return i;
            }
        }

        return -1;
    }

    @Override
    public int lastIndexOf(Object object) {
        for (int i = this.elements.length - 1; i >= 0; i--) {
            if (object == this.elements[i]) {
                return i;
            }
        }

        return -1;
    }

    @Override
    public ListIterator<T> listIterator() {
        return new ArrayBackedIterator<>(this.elements, 0);
    }

    @Override
    public ListIterator<T> listIterator(int nextIndex) {
        return new ArrayBackedIterator<>(this.elements, nextIndex);
    }

    @Override
    public List<T> subList(int i, int i2) {
        throw new UnsupportedOperationException();
    }

    @Environment(EnvType.CLIENT)
    private static final class ArrayBackedIterator<T> implements ListIterator<T> {
        private final T[] elements;
        private int nextIndex;

        private ArrayBackedIterator(T[] objectArray, int nextIndex) {
            this.elements = objectArray;
            this.nextIndex = nextIndex;
        }

        @Override
        public boolean hasNext() {
            return this.nextIndex < this.elements.length;
        }

        @Override
        public boolean hasPrevious() {
            return this.nextIndex > 0;
        }

        @Override
        public T next() {
            if (!this.hasNext()) {
                throw new NoSuchElementException();
            } else {
                return this.elements[this.nextIndex++];
            }
        }

        @Override
        public T previous() {
            if (!this.hasPrevious()) {
                throw new NoSuchElementException();
            } else {
                return this.elements[--this.nextIndex];
            }
        }

        @Override
        public int nextIndex() {
            return this.nextIndex;
        }

        @Override
        public int previousIndex() {
            return this.nextIndex - 1;
        }

        @Override
        public void remove() {
            throw new UnsupportedOperationException();
        }

        @Override
        public void set(T value) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void add(T value) {
            throw new UnsupportedOperationException();
        }
    }
}
