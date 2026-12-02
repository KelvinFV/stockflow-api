package com.stockflow.catalog.product;

import com.stockflow.catalog.category.Category;
import com.stockflow.catalog.category.CategoryRepository;
import com.stockflow.shared.api.PageResponse;
import com.stockflow.shared.error.ConflictException;
import com.stockflow.shared.error.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(
            ProductRepository productRepository,
            CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        String sku = normalizeSku(request.sku());
        ensureSkuIsAvailable(sku, null);
        Category category = getActiveCategory(request.categoryId());

        Product product = new Product(
                sku,
                normalizeName(request.name()),
                normalizeDescription(request.description()),
                request.unitPrice(),
                category,
                normalizeMinimumStock(request.minimumStock()));
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(UUID id) {
        return ProductResponse.from(getProduct(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<ProductResponse> search(
            String name,
            UUID categoryId,
            Boolean active,
            Pageable pageable) {
        Specification<Product> specification = (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (name != null && !name.isBlank()) {
                String value = escapeLike(name.trim().toLowerCase(Locale.ROOT));
                predicates.add(criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("name")),
                        "%" + value + "%",
                        '\\'));
            }
            if (categoryId != null) {
                predicates.add(criteriaBuilder.equal(
                        root.get("category").get("id"), categoryId));
            }
            if (active != null) {
                predicates.add(criteriaBuilder.equal(root.get("active"), active));
            }
            return criteriaBuilder.and(predicates.toArray(Predicate[]::new));
        };

        Page<ProductResponse> page = productRepository.findAll(specification, pageable)
                .map(ProductResponse::from);
        return PageResponse.from(page);
    }

    @Transactional
    public ProductResponse update(UUID id, UpdateProductRequest request) {
        Product product = getProduct(id);
        String sku = normalizeSku(request.sku());
        ensureSkuIsAvailable(sku, id);
        Category category = getActiveCategory(request.categoryId());

        product.update(
                sku,
                normalizeName(request.name()),
                normalizeDescription(request.description()),
                request.unitPrice(),
                category,
                normalizeMinimumStock(request.minimumStock()));
        return ProductResponse.from(product);
    }

    @Transactional
    public void deactivate(UUID id) {
        Product product = getProduct(id);
        product.deactivate();
    }

    private Product getProduct(UUID id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Produto não encontrado: " + id));
    }

    private Category getActiveCategory(UUID id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Categoria não encontrada: " + id));
        if (!category.isActive()) {
            throw new ConflictException("Não é possível usar uma categoria inativa.");
        }
        return category;
    }

    private void ensureSkuIsAvailable(String sku, UUID currentId) {
        boolean exists = currentId == null
                ? productRepository.existsBySku(sku)
                : productRepository.existsBySkuAndIdNot(sku, currentId);
        if (exists) {
            throw new ConflictException("Já existe um produto com esse SKU.");
        }
    }

    private String normalizeSku(String sku) {
        return sku.trim().toUpperCase(Locale.ROOT);
    }

    private String normalizeName(String name) {
        return name.trim();
    }

    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.trim();
    }

    private int normalizeMinimumStock(Integer minimumStock) {
        return minimumStock == null ? 0 : minimumStock;
    }

    private String escapeLike(String value) {
        return value.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
