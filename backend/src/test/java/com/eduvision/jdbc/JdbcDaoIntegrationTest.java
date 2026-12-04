package com.eduvision.jdbc;

import com.eduvision.domain.ContentStatus;
import com.eduvision.domain.Role;
import com.eduvision.domain.User;
import com.eduvision.repository.UserRepository;
import com.eduvision.util.PasswordUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Exercises the generic plain-JDBC DAOs against the H2 test profile. */
@SpringBootTest
@ActiveProfiles("test")
class JdbcDaoIntegrationTest {

    @Autowired
    private UserJdbcDao users;

    @Autowired
    private ContentJdbcDao contents;

    @Autowired
    private UserRepository userRepository;

    @Test
    void userDaoReadsPaginationAndCount() {
        User developer = user("JDBC DAO Developer", Role.DEVELOPER);
        developer = userRepository.save(developer);

        UserJdbcDao.UserRow row = users.findById(developer.id).orElseThrow();
        assertEquals("JDBC DAO Developer", row.name());
        assertEquals("DEVELOPER", row.role());
        assertEquals("DEVELOPER", row.userType());

        List<UserJdbcDao.UserRow> page = users.findPage(0, 5);
        assertFalse(page.isEmpty());
        assertTrue(page.size() <= 5);
        assertTrue(users.count() >= 1);
    }

    @Test
    void contentCrudSearchAndPagination() {
        User developer = userRepository.save(user("JDBC Content Developer", Role.DEVELOPER));
        String marker = "T2-JDBC-" + UUID.randomUUID().toString().substring(0, 8);
        Instant now = Instant.now();

        ContentJdbcDao.ContentRow draft = new ContentJdbcDao.ContentRow(null,
                "JDBC Searchable Helmet", "HISTORY", "9", "A disposable JDBC fixture",
                "https://example.com/models/helmet.glb", marker, null, null,
                ContentStatus.DRAFT.name(), developer.id, 1, now, now, null);
        ContentJdbcDao.ContentRow inserted = contents.insert(draft);

        assertNotNull(inserted.id());
        assertEquals(1, inserted.version());
        assertTrue(contents.findById(inserted.id()).isPresent());
        assertTrue(contents.existsByMarkerId(marker));

        ContentJdbcDao.ContentRow changed = new ContentJdbcDao.ContentRow(inserted.id(),
                "JDBC Updated Helmet", inserted.subject(), inserted.grade(), inserted.description(),
                inserted.modelUrl(), inserted.markerId(), inserted.audioUrl(), inserted.videoUrl(),
                ContentStatus.PUBLISHED.name(), inserted.createdById(), inserted.version(),
                inserted.createdAt(), inserted.updatedAt(), inserted.trackingTestReport());
        contents.update(changed);

        ContentJdbcDao.ContentRow updated = contents.findById(inserted.id()).orElseThrow();
        assertEquals("JDBC Updated Helmet", updated.title());
        assertEquals(ContentStatus.PUBLISHED.name(), updated.status());
        assertEquals(2, updated.version());

        List<ContentJdbcDao.ContentRow> found = contents.search(marker, 0, 10);
        assertEquals(1, found.size());
        assertEquals(inserted.id(), found.get(0).id());
        assertEquals(1, contents.countSearch(marker));
        assertEquals(1, contents.searchPublished("JDBC Updated Helmet", 0, 10).size());
        assertEquals(1, contents.searchByCreator(developer.id, marker, 0, 10).size());

        assertTrue(contents.deleteById(inserted.id()));
        assertTrue(contents.findById(inserted.id()).isEmpty());
    }

    private static User user(String name, Role role) {
        User user = User.create(name, "jdbc-" + UUID.randomUUID() + "@example.com",
                PasswordUtil.hash("Test@123"), role, null);
        user.setCreatedAt(Instant.now());
        return user;
    }
}
