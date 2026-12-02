package com.shop.service;

import com.shop.dto.ProductResponse;
import com.shop.dto.ProductUpsertRequest;
import com.shop.exception.ConflictException;
import com.shop.exception.ResourceNotFoundException;
import com.shop.model.Product;
import com.shop.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;
    private final InventoryService inventoryService;

    @Transactional(readOnly = true)
    public List<ProductResponse> getAll(String category, String query) {
        String normalizedCategory = normalizeCategory(category);
        String q = query == null ? "" : query.trim();

        List<Product> products;
        if (normalizedCategory == null && q.isEmpty()) {
            products = productRepository.findAllByOrderByNameAscIdAsc();
        } else if (normalizedCategory != null && q.isEmpty()) {
            products = productRepository.findByCategoryOrderByNameAscIdAsc(normalizedCategory);
        } else if (normalizedCategory == null) {
            products = productRepository.searchByText(q);
        } else {
            products = productRepository.searchByCategoryAndText(normalizedCategory, q);
        }
        return products.stream().map(ProductResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        return productRepository.findById(id)
                .map(ProductResponse::from)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", id));
    }

    /** Creates with quantity 0, then records an OPENING_BALANCE ledger entry if stock was supplied. */
    @Transactional
    public ProductResponse create(ProductUpsertRequest req, Long actorUserId) {
        validatePrices(req);
        Product p = new Product();
        applyMetadata(p, req);
        p = productRepository.saveAndFlush(p);
        Integer initial = req.initialQuantity();
        if (initial != null && initial > 0) {
            inventoryService.openingBalance(p.getId(), initial, actorUserId);
        }
        return ProductResponse.from(productRepository.findById(p.getId()).orElseThrow());
    }

    /** Metadata only. Stock is never overwritten here - use InventoryService. */
    @Transactional
    public ProductResponse update(Long id, ProductUpsertRequest req) {
        validatePrices(req);
        Product p = productRepository.findById(id)
                .orElseThrow(() -> ResourceNotFoundException.of("Product", id));
        applyMetadata(p, req);
        productRepository.saveAndFlush(p);
        return ProductResponse.from(p);
    }

    @Transactional
    public void delete(Long id) {
        if (!productRepository.existsById(id)) {
            throw ResourceNotFoundException.of("Product", id);
        }
        try {
            productRepository.deleteById(id);
            productRepository.flush();
        } catch (DataAccessException ex) {
            throw new ConflictException("PRODUCT_IN_USE",
                    "Product has order or inventory history and cannot be deleted");
        }
    }

    private static void applyMetadata(Product p, ProductUpsertRequest req) {
        p.setName(req.name().trim());
        p.setDescription(req.description());
        p.setCategory(req.category());
        p.setPrice(req.price());
        p.setMrp(req.mrp());
        p.setImageUrl(req.imageUrl());
    }

    private static void validatePrices(ProductUpsertRequest req) {
        if (req.mrp().compareTo(req.price()) < 0) {
            throw new IllegalArgumentException("mrp must be greater than or equal to price");
        }
    }

    private static String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        return switch (category.trim().toLowerCase(Locale.ROOT)) {
            case "electronics" -> "Electronics";
            case "fashion" -> "Fashion";
            case "home" -> "Home";
            default -> category.trim();
        };
    }
}
