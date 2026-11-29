package com.serviceflow.repo;

import com.serviceflow.domain.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Page<User> findByRole(String role, Pageable pageable);

    @Query("select u.role, count(u) from User u group by u.role")
    List<Object[]> countByRole();
}
