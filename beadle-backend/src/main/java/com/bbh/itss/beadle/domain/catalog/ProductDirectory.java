package com.bbh.itss.beadle.domain.catalog;

import java.util.Optional;

public interface ProductDirectory {

    Optional<ProductIdentity> findProductByName(String name);

    boolean businessServiceExists(long id);

    record ProductIdentity(long id, String name) {

        boolean isProduct(Long productId) {
            return productId != null && productId == id;
        }
    }
}
