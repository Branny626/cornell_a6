package a5;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * A map with keys of type 'K' and values of type `V`, implemented using a hash table with linear
 * probing.
 */
public class ProbingHashMap<K, V> implements Map<K, V> {
    /**
     * Represents an association of a key `key` (of type `K`) with a value `value` (of type `V`).
     */
    private record Entry<K, V>(K key, V value) { }

    /**
     * Represents a tombstone. If an entry at index `i` is removed, element `i` will be replaced
     * by a reference to this object. Tombstones count toward the load factor, and are cleared when
     * the hash table is resized.
     */
    @SuppressWarnings("rawtypes")
    private static final Entry TOMBSTONE = new Entry<>(null, null);

    /**
     * The initial capacity of the hash table for new instances of `ProbingHashMap`.
     */
    private static final int INITIAL_CAPACITY = 16;

    /**
     * The maximum load factor (inclusive) that is allowed in the `entries` hash table. If the load
     * factor ever exceeds this maximum, then the hash table length must be immediately doubled to
     * reduce the load factor. Must have `0 < MAX_LOAD_FACTOR < 1`.
     */
    public static final double MAX_LOAD_FACTOR = 0.5;

    /**
     * The probing hash table backing this map. Indices (i.e., buckets) that don't currently store an
     * entry (possibly a TOMBSTONE) are `null`. If this map contains an entry with a key whose hash
     * code maps to index `i`, then the (unique) entry containing that key is reachable via linear
     * search starting at index `i` (wrapping around the array if necessary) without encountering
     * `null`.
     */
    private Entry<K, V>[] entries;

    /**
     * The number of keys currently in this map (non-null, non-tombstone entries in `entries`).
     * Invariant: 0 <= size <= entries.length.
     */
    private int size;

    /**
     * The number of tombstones currently in `entries`, i.e., the number of indices `i` such that
     * `entries[i] == TOMBSTONE`.
     * Invariant: 0 <= unclearedTombs and size + unclearedTombs <= entries.length.
     */
    private int unclearedTombs;

    /**
     * Create a new empty `ProbingHashMap`.
     */
    @SuppressWarnings("unchecked")
    public ProbingHashMap() {
        entries = new Entry[INITIAL_CAPACITY];
        size = 0;
        unclearedTombs = 0;
    }

    /**
     * Returns the number of keys currently associated with values in this map. Runs in O(1) time.
     */
    @Override
    public int size() {
        return size;
    }

    /**
     * Returns the current load factor of the hash table backing this map. Runs in O(1) time.
     */
    private double loadFactor() {
        return ((double)size+unclearedTombs)/entries.length;
    }


    /**
     * If `key` is a key in this map, return the index in `entries` for this key. Otherwise, returns
     * the first index of a `null` or tombstone entry in the table at or after the index
     * corresponding to the key's hash code (wrapping around).
     */
    private int findEntry(K key) {
        int i = ((key.hashCode() % entries.length) + entries.length) % entries.length;
        int firstTomb = -1;
        while(entries[i]!=null){
            if (entries[i].key()==null){
                firstTomb = (firstTomb==-1)? i : firstTomb;
            }
            else if(entries[i].key().equals(key)){
                return i;
            }
            i = (i+1) % entries.length;
        }
        return (firstTomb==-1)? i : firstTomb;
    }

    /**
     * Returns whether a value is associated with the given `key`.
     * Runs in O(1) expected time.
     */
    @Override
    public boolean containsKey(K key) {
        if(entries[findEntry(key)] == null || entries[findEntry(key)].key() == null){
            return false;
        }
        return true;
    }

    /**
     * Returns the value associated with the given `key`. Throws a `NoSuchElementException` if no
     * value is associated with that key. Requires `key` is not null. Runs in O(1) expected time.
     */
    @Override
    public V get(K key) {
        if (containsKey(key)){
            return entries[findEntry(key)].value();
        }
        throw new NoSuchElementException();
    }

    /**
     * Associates the given `value` to the given `key`. Requires `key` and `value` are not null.
     * Runs in O(1) expected time.
     */
    @Override
    public void put(K key, V value) {
        Entry<K,V> check = entries[findEntry(key)];
        if(check == TOMBSTONE || check == null){
            size++;
            if(check == TOMBSTONE){
                unclearedTombs--;
            }
        }
        entries[findEntry(key)] = new Entry<K,V>(key,value);
        if (loadFactor() > MAX_LOAD_FACTOR){
            resize();
        }
    }

    /**
     * Doubles the capacity of 'entries' when the load factor of entries is greater than its maximum load capacity
     * (0.5) in ths case. Every entry is rehashed into table determined by its key's hash code and the new capacity.
     * Tombstones are omitted and not carried over, `unclearedTombs` is reset to 0. Size is unchanged, runs in O(N) time.
     */

    @SuppressWarnings("unchecked")
    private void resize(){
        unclearedTombs = 0;
        Entry<K, V>[] copy = entries;
        entries = new Entry[2*copy.length];
        for (int i = 0; i< copy.length; i++){
            if (copy[i] !=null && copy[i].key()!= null){
                entries[findEntry(copy[i].key())] = copy[i];
            }
        }
    }


    /**
     * Removes the entry associated with the given `key` and returns its `value`. Throws a
     * `NoSuchElementException` if no value is associated with that key. Requires `key` is not null.
     * Runs in O(1) expected time.
     */
    @Override
    @SuppressWarnings("unchecked")
    public V remove(K key) {
        if (entries[findEntry(key)] == null || entries[findEntry(key)] == TOMBSTONE){
            throw new NoSuchElementException();
        }
        Entry<K,V> i = entries[findEntry(key)];
        entries[findEntry(key)] = TOMBSTONE;
        unclearedTombs++;
        size--;
        return i.value();
    }

    /**
     * Returns a new ProbingHashMapIterator()
     */
    @Override
    public Iterator<K> iterator() {
        return new ProbingHashMapIterator();
    }

    /**
     * An iterator over the keys in this hash table. This map must not be structurally
     * modified while any such iterators are alive.
     */
    private class ProbingHashMapIterator implements Iterator<K> {

        /**
         * The index of the entry in `entries` containing the next value to yield, or
         * `entries.length` if all values have been yielded.
         */
        private int iNext;

        /**
         * Create a new iterator over this dictionary's keys.
         */
        ProbingHashMapIterator() {
            iNext = 0;
            findNext();
        }

        /**
         * Set `iNext` to the first index `i` not less than the current value of `iNext` such that
         * `entries[i] != null` and 'entries[i] != TOMBSTONE', or set it to `entries.length` if
         * there are no remaining non-null and non-tombstone entries.  Note that if `iNext` is
         * already the index of a non-null and non-tombstone entry, then it will not be changed.
         */
        private void findNext() {
            while (iNext < entries.length && (entries[iNext] == null || entries[iNext] == TOMBSTONE)) {
                iNext += 1;
            }
        }

        /**
         * Returns true if the iteration has more elements.
         */
        @Override
        public boolean hasNext() {
            return iNext < entries.length;
        }

        /**
         * Returns the next element in the iteration
         */
        @Override
        public K next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            K ans = entries[iNext].key;
            iNext += 1;
            findNext();
            return ans;
        }
    }
}
