package com.aegispay.sdk.caching;

/**
 * Shared atomic Redis Lua scripts used across AegisPay services.
 */
public final class RedisScripts {

    /**
     * Atomic sliding-window counter using a sorted set.
     * KEYS[1] = tenant-prefixed velocity key
     * ARGV[1] = current epoch ms
     * ARGV[2] = window size in ms
     * ARGV[3] = max allowed requests in window
     * ARGV[4] = unique member id
     * Returns: { allowed (1 or 0), currentCount, retryAfterMs }
     */
    public static final String SLIDING_WINDOW_RATE_LIMIT_LUA = """
            local key = KEYS[1]
            local now = tonumber(ARGV[1])
            local window = tonumber(ARGV[2])
            local limit = tonumber(ARGV[3])
            local member = ARGV[4]
            local windowStart = now - window
            redis.call('ZREMRANGEBYSCORE', key, '-inf', windowStart)
            local count = redis.call('ZCARD', key)
            if count >= limit then
              local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
              local retryAfter = 0
              if #oldest >= 2 then
                retryAfter = math.max(0, math.floor((tonumber(oldest[2]) + window) - now))
              end
              return {0, count, retryAfter}
            end
            redis.call('ZADD', key, now, member)
            redis.call('PEXPIRE', key, window)
            return {1, count + 1, 0}
            """;

    private RedisScripts() {}
}
