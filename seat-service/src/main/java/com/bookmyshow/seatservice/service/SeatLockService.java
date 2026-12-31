package com.bookmyshow.seatservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * Distributed seat lock using Redis
 *
 * Key = seat:lock:{showId}:{seatNumber}
 * value = selection owner or the unique pending booking owner
 * TTL = 5 minutes
 */

@Service
@RequiredArgsConstructor
public class SeatLockService {

    private final StringRedisTemplate template;

    @Value("${seat.hold-seconds}")
    private long holdSeconds;

    public String key(Long showId, String seatNumber){
        return "seat:lock:"+showId+":"+seatNumber;
    }

    // Read ownership and expiry in one snapshot. Only expose a TTL to the selecting user.
    private static final DefaultRedisScript<List> HOLD_TIMES = new DefaultRedisScript<>("""
            local owners = redis.call('mget', unpack(KEYS))
            local result = {}
            for i, key in ipairs(KEYS) do
                if not owners[i] then
                    result[i] = 0
                elseif owners[i] == ARGV[1] then
                    result[i] = math.max(1, redis.call('pttl', key))
                else
                    result[i] = -1
                end
            end
            return result
            """, List.class);

    /** Zero means available, negative means held by another selection or booking. */
    @SuppressWarnings("unchecked")
    public List<Long> holdTimes(List<String> keys, Long userId) {
        return template.execute(HOLD_TIMES, keys, userId == null ? "" : selectionOwner(userId));
    }

    public String selectionOwner(Long userId) {
        return "selection:" + userId;
    }

    // Limit each user to ten active selections for a show, even across tabs.
    private static final DefaultRedisScript<Long> SELECT = new DefaultRedisScript<>("""
            local target = KEYS[tonumber(ARGV[3])]
            local owner = redis.call('get', target)
            if owner == ARGV[1] then return 1 end
            if owner then return 0 end
            local count = 0
            for _, key in ipairs(KEYS) do
                if redis.call('get', key) == ARGV[1] then count = count + 1 end
            end
            if count >= 10 then return -1 end
            redis.call('set', target, ARGV[1], 'EX', ARGV[2])
            return 1
            """, Long.class);

    public long select(List<String> keys, int index, Long userId) {
        return template.execute(SELECT, keys, selectionOwner(userId),
                String.valueOf(holdSeconds), String.valueOf(index + 1));
    }

    // Validate all seats before changing any. Direct booking clients can also claim free seats.
    private static final DefaultRedisScript<Long> CHECKOUT = new DefaultRedisScript<>("""
            for i, key in ipairs(KEYS) do
                local owner = redis.call('get', key)
                if owner and owner ~= ARGV[1] then return i end
            end
            for _, key in ipairs(KEYS) do
                redis.call('set', key, ARGV[2], 'EX', ARGV[3])
            end
            return 0
            """, Long.class);

    public long checkout(Long showId, List<String> seats, Long userId, String owner) {
        List<String> keys = seats.stream().map(n -> key(showId, n)).toList();
        return template.execute(CHECKOUT, keys, selectionOwner(userId), owner, String.valueOf(holdSeconds));
    }

    public boolean isOwner(Long showId, String seatNumber, String owner) {
        return owner.equals(template.opsForValue().get(key(showId, seatNumber)));
    }

    public boolean release(Long showId, String seatNumber, String owner) {
        Long result = template.execute(RELEASE_SCRIPT, Collections.singletonList(key(showId, seatNumber)), owner);
        return Long.valueOf(1).equals(result);
    }

    private static final DefaultRedisScript<Long> RELEASE_SCRIPT = new DefaultRedisScript<>(
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end",
            Long.class
    );
}
