package com.brunonegro.auth_service.repository;

import com.brunonegro.auth_service.model.UserSec;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface IUserSecRepository extends JpaRepository<UserSec, Long> {

    Optional<UserSec> findByUsername(String username);
}
