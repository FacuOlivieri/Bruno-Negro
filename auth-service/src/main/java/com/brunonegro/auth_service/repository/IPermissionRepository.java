package com.brunonegro.auth_service.repository;

import com.brunonegro.auth_service.model.Permission;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IPermissionRepository extends JpaRepository<Permission, Long> {
}
