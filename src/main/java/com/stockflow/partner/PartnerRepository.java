package com.stockflow.partner;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PartnerRepository extends JpaRepository<Partner, UUID> {
    List<Partner> findAllByType(PartnerType type, Sort sort);
    Optional<Partner> findByIdAndTypeAndActiveTrue(UUID id, PartnerType type);
}
