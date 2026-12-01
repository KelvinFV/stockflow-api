package com.stockflow.catalog.category;

import com.stockflow.catalog.product.ProductRepository;
import com.stockflow.shared.error.ConflictException;
import com.stockflow.shared.error.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(
            CategoryRepository categoryRepository,
            ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    @Transactional
    public CategoryResponse create(CreateCategoryRequest request) {
        String name = normalizeName(request.name());
        ensureNameIsAvailable(name, null);
        return CategoryResponse.from(categoryRepository.save(new Category(name)));
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAll(Sort.by(Sort.Direction.ASC, "name")).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(UUID id) {
        return CategoryResponse.from(getCategory(id));
    }

    @Transactional
    public CategoryResponse update(UUID id, UpdateCategoryRequest request) {
        Category category = getCategory(id);
        String name = normalizeName(request.name());
        ensureNameIsAvailable(name, id);
        category.rename(name);
        return CategoryResponse.from(category);
    }

    @Transactional
    public void deactivate(UUID id) {
        Category category = getCategory(id);
        if (!category.isActive()) {
            return;
        }
        if (productRepository.existsByCategoryIdAndActiveTrue(id)) {
            throw new ConflictException(
                    "Desative os produtos ativos antes de desativar esta categoria.");
        }
        category.deactivate();
    }

    private Category getCategory(UUID id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Categoria não encontrada: " + id));
    }

    private void ensureNameIsAvailable(String name, UUID currentId) {
        boolean exists = currentId == null
                ? categoryRepository.existsByNameIgnoreCase(name)
                : categoryRepository.existsByNameIgnoreCaseAndIdNot(name, currentId);
        if (exists) {
            throw new ConflictException("Já existe uma categoria com esse nome.");
        }
    }

    private String normalizeName(String name) {
        return name.trim();
    }
}
