local current = redis.call('HGET', KEYS[1], 'version') or '0'
if current ~= ARGV[1] then
    return 0
end

redis.call('HSET', KEYS[1], 'version', ARGV[2], 'data', ARGV[3])
redis.call('EXPIRE', KEYS[1], ARGV[4])

if ARGV[6] == '1' then
    redis.call('SADD', KEYS[2], ARGV[5])
else
    redis.call('SREM', KEYS[2], ARGV[5])
end
return 1
