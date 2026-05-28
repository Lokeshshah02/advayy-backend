package com.advayy.backend.repository;

import com.advayy.backend.model.Product;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends MongoRepository<Product, String> {
    List<Product> findByStoreId(String storeId);
    List<Product> findByStoreIdAndCategoryId(String storeId, String categoryId);
    List<Product> findByStoreIdIn(List<String> storeIds);

    @Query("{ 'storeId': { $in: ?0 }, $or: [ { 'name': { $regex: ?1, $options: 'i' } }, { 'description': { $regex: ?1, $options: 'i' } }, { 'tags': { $regex: ?1, $options: 'i' } } ] }")
    List<Product> searchProductsInStores(List<String> storeIds, String searchTerm);
}
