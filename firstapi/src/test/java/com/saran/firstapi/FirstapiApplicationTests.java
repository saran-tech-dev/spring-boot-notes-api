package com.saran.firstapi;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@Disabled("Integration smoke test requires PostgreSQL, Redis, and env secrets")
@SpringBootTest
class FirstapiApplicationTests {

    @Test
    void contextLoads() {
    }
}
