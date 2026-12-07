package ru.nodewatch.repository;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.entity.Administrator;

public interface AdministratorRepository extends JpaRepository<Administrator, Short> {
    Optional<Administrator> findByLogin(String login);

    /** Одноразовая вставка не может перезаписать пароль существующего администратора. */
    @Modifying
    @Transactional
    @Query(value = """
            INSERT INTO administrator (singleton_id, login, password_hash, created_at)
            VALUES (1, :login, :hash, :createdAt) ON CONFLICT (singleton_id) DO NOTHING
            """, nativeQuery = true)
    int provision(@Param("login") String login, @Param("hash") String hash,
                  @Param("createdAt") Instant createdAt);
}
