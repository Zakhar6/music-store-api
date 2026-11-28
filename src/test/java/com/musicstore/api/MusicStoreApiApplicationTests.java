package com.musicstore.api;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/music_store_test",
        "spring.flyway.baseline-on-migrate=false",
        "ADMIN_PASSWORD=TestAdmin123",
        "USER_PASSWORD=TestUser123"
})
class MusicStoreApiApplicationTests {

    @Test
    void contextLoads() {
    }
}