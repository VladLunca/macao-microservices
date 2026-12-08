local current = redis.call('HGET', KEYS[1], 'version') or '0'
if current ~= ARGV[1] then
    return 0
end

redis.call('DEL', KEYS[1])
redis.call('SREM', KEYS[2], ARGV[2])
return 1
