
package com.enterprise.embeddingvectordatabase.user.repository;

import com.enterprise.embeddingvectordatabase.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
