package com.stockflow.partner;

import com.stockflow.shared.error.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PartnerService {

    private final PartnerRepository repository;

    public PartnerService(PartnerRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public PartnerResponse create(PartnerType type, PartnerRequest request) {
        return PartnerResponse.from(repository.save(new Partner(type, normalize(request.name()),
                normalizeOptional(request.email()), normalizeOptional(request.phone()))));
    }

    @Transactional(readOnly = true)
    public List<PartnerResponse> findAll(PartnerType type) {
        return repository.findAllByType(type, Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(PartnerResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public PartnerResponse findById(PartnerType type, UUID id) {
        return PartnerResponse.from(getPartner(type, id));
    }

    @Transactional
    public PartnerResponse update(PartnerType type, UUID id, PartnerRequest request) {
        Partner partner = getPartner(type, id);
        partner.update(normalize(request.name()), normalizeOptional(request.email()),
                normalizeOptional(request.phone()));
        return PartnerResponse.from(partner);
    }

    @Transactional
    public void deactivate(PartnerType type, UUID id) {
        getPartner(type, id).deactivate();
    }

    private Partner getPartner(PartnerType type, UUID id) {
        Partner partner = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cadastro não encontrado: " + id));
        if (partner.getType() != type) {
            throw new ResourceNotFoundException("Cadastro não encontrado: " + id);
        }
        return partner;
    }

    private String normalize(String value) { return value.trim(); }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
