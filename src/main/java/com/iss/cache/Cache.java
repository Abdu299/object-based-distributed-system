package com.iss.cache;

import java.util.*;
import java.util.concurrent.Callable;

/*
 * The Cache decorator stores function outputs in a cache keyed by a hash of the input parameters
 * this decorator can be applied to provide caching for any function
 * it features two caching modes when it comes to popping old entries First In First Out and First In Last Out
 */

public class Cache {
  public enum Policy {
    FIFO, OLDEST
  }

  private final Map<Key, Object> map;
  private final int capacity;
  private final String logPrefix;
  private final boolean enabled;

  public Cache(int capacity, Policy policy, String logPrefix, boolean enabled) {
    this.capacity = capacity;
    this.logPrefix = logPrefix != null ? logPrefix : "Cache";
    this.enabled = enabled;

    if (!enabled) {
      this.map = Collections.emptyMap();
      return;
    }

    // This sets the accessOrder of the LinkedHashMap (FIFO or LIFO)
    final boolean accessOrder = (policy == Policy.OLDEST);

    LinkedHashMap<Key, Object> lhm = new LinkedHashMap<Key, Object>(16, 0.75f, accessOrder) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<Key, Object> eldest) {
        boolean evict = size() > Cache.this.capacity;
        if (evict) {
          System.out.printf("[%s] EVICT %s%n", Cache.this.logPrefix, eldest.getKey());
        }
        return evict;
      }
    };

    this.map = Collections.synchronizedMap(lhm);
  }

  /*
   * This method checks if a key exists in the LinkedHashMap
   * if it exists it returns the result from the LinkedHashMap
   * else it calls the method and puts the result in the LinkedHashMap
   */
  @SuppressWarnings("unchecked")
  public <T> T call(String methodName, Callable<T> compute, Object... rawArgs) {
    Key key = Key.of(methodName, rawArgs);

    if (!enabled) {
      System.out.printf("[%s] DISABLED (bypassing cache for %s)%n", logPrefix, key);
      try {
        return compute.call();
      } catch (Exception e) {
        throw new RuntimeException(e);
      }
    }

    Object hit = map.get(key);
    if (hit != null) {
      System.out.printf("[%s] HIT %s%n", logPrefix, key);
      return (T) hit;
    }

    System.out.printf("[%s] MISS %s%n", logPrefix, key);
    try {
      T val = compute.call();
      map.put(key, val);
      return val;
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  /*
   * This class functions as the key for the cache entries
   * it takes a method name and all its parameters as input
   * and generates a hash of this.
   * the hash is used by the LinkedHashMap to store the cache entry
   */
  private static final class Key {
    private final String method;
    private final List<Object> args;
    private final int hash;

    private Key(String method, List<Object> args) {
      this.method = method;
      this.args = Collections.unmodifiableList(args);
      this.hash = Objects.hash(method, this.args);
    }

    static Key of(String method, Object[] args) {
      return new Key(method, Arrays.asList(Arrays.copyOf(args, args.length)));
    }

    @Override
    public boolean equals(Object o) {
      if (this == o)
        return true;
      if (!(o instanceof Key))
        return false;
      Key k = (Key) o;
      return method.equals(k.method) && args.equals(k.args);
    }

    @Override
    public int hashCode() {
      return hash;
    }

    @Override
    public String toString() {
      return method + args;
    }
  }
}
