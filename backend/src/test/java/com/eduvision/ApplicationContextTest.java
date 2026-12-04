package com.eduvision;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.eduvision.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

/** Loads the full Spring context against the in-memory H2 test profile. */
@SpringBootTest
@ActiveProfiles("test")
class ApplicationContextTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void contextLoadsWithH2TestProfile() {
        assertNotNull(context.getBean(UserRepository.class));
    }
}
