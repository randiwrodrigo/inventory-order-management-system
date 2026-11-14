package com.inventory.inventory_management.service;

import com.inventory.inventory_management.dto.ProductRequest;
import com.inventory.inventory_management.dto.ProductResponse;
import com.inventory.inventory_management.entity.Product;
import com.inventory.inventory_management.exception.DuplicateSkuException;
import com.inventory.inventory_management.exception.ProductNotFoundException;
import com.inventory.inventory_management.repository.ProductRepository;
import org.springframework.stereotype.Service;

import java.util.List;


@Service
public class ProductService {

    private final ProductRepository productRepository;

    public ProductService(ProductRepository productRepository) {
        this.productRepository = productRepository;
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

        return ProductResponse.from(productRepository.save(product));
    }

    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(ProductResponse::from)
                .toList();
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

        // Save the updated product
        return ProductResponse.from(productRepository.save(existingProduct));
    }


    public void deleteProduct(Long id) {

        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }

        productRepository.deleteById(id);
    }

    private Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

}
