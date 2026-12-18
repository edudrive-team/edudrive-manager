package com.edudrive.packages.infrastructure.persistence.repository;

import com.edudrive.packages.infrastructure.persistence.entity.PackageHoldEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SpringDataHoldRepository extends JpaRepository<PackageHoldEntity, UUID> {}
