package com.ngogia.eshop.catalog.shared.exception;

public class CatalogUniquenessException extends RuntimeException {

    public CatalogUniquenessException(String keyType, String value) {
        super(keyType + " already exists: " + value);
    }
}
