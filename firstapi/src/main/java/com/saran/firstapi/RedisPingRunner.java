package com.saran.firstapi;

import org.springframework.boot.CommandLineRunner;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
public class RedisPingRunner implements CommandLineRunner {
    private final StringRedisTemplate  stringRedisTemplate;

    public RedisPingRunner(StringRedisTemplate stringRedisTemplate){
        this.stringRedisTemplate=stringRedisTemplate;
    }

    @Override
    public void run(String... args){
        if(stringRedisTemplate.getConnectionFactory() instanceof LettuceConnectionFactory lcf){
            RedisStandaloneConfiguration cfg = lcf.getStandaloneConfiguration();
            String pwStatus = cfg.getPassword().isPresent()
                    ?"PRESENT (" + cfg.getPassword().get().length + " chars)"
                    : "EMPTY";
            System.out.println("REDIS CONGIF -> host="+ lcf.getHostName()
            +", port = "+lcf.getPort()
            +", ssl = " + lcf.isUseSsl()
            +", username = " + cfg.getUsername()
            +", password=" + pwStatus);
        }
        try{
            stringRedisTemplate.opsForValue().set(
                    "firstapi:ping",
                    "connected",
                    Duration.ofSeconds(60) // 60-seconds TTL(Time to live)
            );
            String value = stringRedisTemplate.opsForValue().get("firstapi:ping");
            System.out.println("REDIS CHECK PASSED -> firstapi:ping = "+value);
        }catch(Exception ex){
            System.out.println("REDIS CHECK FAILED -> "+ex.getClass().getSimpleName() + ": " +ex.getMessage());
            Throwable cause = ex.getCause();
            int depth = 1;
            while(cause != null && depth <= 5){
                System.out.println(" CAUSE " + depth +" -> "+cause.getClass().getSimpleName()+": "+ cause.getMessage());
                cause = cause.getCause();
                depth++;
            }
        }
    }

}
