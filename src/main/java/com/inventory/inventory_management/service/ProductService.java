package com.inventory.inventory_management.service;

import com.inventory.inventory_management.dto.PageResponse;
import com.inventory.inventory_management.dto.ProductRequest;
import com.inventory.inventory_management.dto.ProductResponse;
import com.inventory.inventory_management.entity.Product;
import com.inventory.inventory_management.exception.DuplicateSkuException;
import com.inventory.inventory_management.exception.InsufficientStockException;
import com.inventory.inventory_management.exception.InvalidSortFieldException;
import com.inventory.inventory_management.exception.ProductInUseException;
import com.inventory.inventory_management.exception.ProductNotFoundException;
import com.inventory.inventory_management.repository.OrderItemRepository;
import com.inventory.inventory_management.repository.ProductRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.inventory.inventory_management.service.CategoryService;
import com.inventory.inventory_management.entity.Category;

import java.util.Set;


@Service
public class ProductService {

    private static final Set<String> SORTABLE_FIELDS =
            Set.of("id", "name", "sku", "price", "quantity");

    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final OrderItemRepository orderItemRepository;

    public ProductService(
            ProductRepository productRepository,
            CategoryService categoryService,
            OrderItemRepository orderItemRepository) {

        this.productRepository = productRepository;
        this.categoryService = categoryService;
        this.orderItemRepository = orderItemRepository;
    }


    public ProductResponse addProduct(ProductRequest request) {

        if (productRepository.existsBySku(request.sku())) {
            throw new DuplicateSkuException(request.sku());
        }

        Product product = new Product();
        product.setName(request.name());
        product.setSku(request.sku());
        product.setPrice(request.price());
        product.setQuantity(request.quantity());

        // Assign category
        product.setCategory(findCategory(request.categoryId()));

        return ProductResponse.from(productRepository.save(product));
    }


    public PageResponse<ProductResponse> getProducts(Long categoryId, String name, Pageable pageable) {

        validateSort(pageable);

        // Report an unknown category instead of returning an empty list
        if (categoryId != null) {
            findCategory(categoryId);
        }

        String nameFilter = name == null ? "" : name.trim();

        return PageResponse.from(
                productRepository.search(categoryId, nameFilter, pageable)
                        .map(ProductResponse::from)
        );
    }

    // Products whose stock is at or below the threshold, lowest stock first by default
    public PageResponse<ProductResponse> getLowStockProducts(int threshold, Pageable pageable) {

        validateSort(pageable);

        return PageResponse.from(
                productRepository.findByQuantityLessThanEqual(threshold, pageable)
                        .map(ProductResponse::from)
        );
    }

    public ProductResponse getProductById(Long id) {
        return ProductResponse.from(findProduct(id));
    }

    public ProductResponse updateProduct(Long id, ProductRequest request) {

        // Find the existing product
        Product existingProduct = findProduct(id);

        // Check whether the new SKU belongs to another product
        if (!existingProduct.getSku().equals(request.sku())
                && productRepository.existsBySku(request.sku())) {

            throw new DuplicateSkuException(request.sku());
        }

        // Update the existing product's fields
        existingProduct.setName(request.name());
        existingProduct.setSku(request.sku());
        existingProduct.setPrice(request.price());
        existingProduct.setQuantity(request.quantity());
        existingProduct.setCategory(findCategory(request.categoryId()));

        // Save the updated product
        return ProductResponse.from(productRepository.save(existingProduct));
    }


    @Transactional
    public ProductResponse adjustStock(Long id, int adjustment) {

        if (productRepository.adjustStock(id, adjustment) == 0) {
            // Nothing was updated: either the product is missing or stock would go below zero
            findProduct(id);
            throw new InsufficientStockException(id);
        }

        return ProductResponse.from(findProduct(id));
    }

    public void deleteProduct(Long id) {

        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }

        if (orderItemRepository.existsByProduct_Id(id)) {
            throw new ProductInUseException(id);
        }

        productRepository.deleteById(id);
    }

    // Reject unknown sort fields before they reach the query
    private void validateSort(Pageable pageable) {
        pageable.getSort().forEach(order -> {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidSortFieldException(order.getProperty());
            }
        });
    }

    private Category findCategory(Long categoryId) {
        return categoryService.findCategory(categoryId);
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

}
