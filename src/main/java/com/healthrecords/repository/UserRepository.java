package com.healthrecords.repository;

import com.healthrecords.model.User;
import com.healthrecords.model.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByEmailAndEnabledTrue(String email);
    Optional<User> findByIdAndEnabledTrue(Long id);
    boolean existsByEmail(String email);
    List<User> findByRole(UserRole role);
    List<User> findByRoleAndEnabledTrue(UserRole role);
    List<User> findAllByEnabledTrue();
    long countByRoleAndEnabledTrue(UserRole role);
}
