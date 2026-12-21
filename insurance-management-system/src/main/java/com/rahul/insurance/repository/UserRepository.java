package com.rahul.insurance.repository;

import com.rahul.insurance.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    @EntityGraph(attributePaths = {"customer"})
    Optional<User> findByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"customer"})
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findWithCustomerById(@Param("id") Long id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByRole(User.Role role);

    Optional<User> findByCustomerId(Long customerId);

    boolean existsByCustomerId(Long customerId);

    @Query("SELECT u.customer.id FROM User u WHERE u.customer IS NOT NULL")
    java.util.Set<Long> findLinkedCustomerIds();

    List<User> findAllByOrderByCreatedAtDesc();
}
