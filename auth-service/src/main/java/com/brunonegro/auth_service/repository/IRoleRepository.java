package com.brunonegro.auth_service.repository;

import com.brunonegro.auth_service.model.Role;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IRoleRepository extends JpaRepository<Role, Long> {
}
