package com.macao.authservice;

import com.macao.authservice.configurations.TestJwtConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@SpringBootTest
@Import({TestcontainersConfiguration.class, TestJwtConfiguration.class})
class AuthServiceApplicationTests {

    @Test
    void contextLoads() {
    }

}
