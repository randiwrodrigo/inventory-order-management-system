
package com.inventory.inventory_management.service;

import com.inventory.inventory_management.dto.CategoryRequest;
import com.inventory.inventory_management.dto.CategoryResponse;
import com.inventory.inventory_management.entity.Category;
import com.inventory.inventory_management.exception.CategoryInUseException;
import com.inventory.inventory_management.repository.CategoryRepository;
import com.inventory.inventory_management.exception.DuplicateCategoryException;
import com.inventory.inventory_management.exception.CategoryNotFoundException;
import org.springframework.stereotype.Service;
import com.inventory.inventory_management.repository.ProductRepository;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository,ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    public CategoryResponse addCategory(CategoryRequest request) {

        if (categoryRepository.existsByName(request.name())) {
            throw new DuplicateCategoryException(request.name());
        }

        Category category = new Category();
        category.setName(request.name());
        category.setDescription(request.description());

        return CategoryResponse.from(categoryRepository.save(category));
    }

    public List<CategoryResponse> getAllCategories() {
        return categoryRepository.findAll()
                .stream()
                .map(CategoryResponse::from)
                .toList();
    }

    public CategoryResponse getCategoryById(Long id) {
        return CategoryResponse.from(findCategory(id));
    }

    // Entity lookup for other services (e.g. assigning a category to a product)
    public Category findCategory(Long id) {

        return categoryRepository.findById(id)
                .orElseThrow(() -> new CategoryNotFoundException(id));
    }

    public CategoryResponse updateCategory(Long id, CategoryRequest request) {

        Category existingCategory = findCategory(id);

        // Check whether the new name belongs to another category
        if (!existingCategory.getName().equals(request.name())
                && categoryRepository.existsByName(request.name())) {

            throw new DuplicateCategoryException(request.name());
        }

        existingCategory.setName(request.name());
        existingCategory.setDescription(request.description());

        return CategoryResponse.from(categoryRepository.save(existingCategory));
    }

    public void deleteCategory(Long id) {

        Category category = findCategory(id);

        if (productRepository.existsByCategory_Id(id)) {
            throw new CategoryInUseException(id);
        }

        categoryRepository.delete(category);
    }
}
