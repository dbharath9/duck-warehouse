package com.duckstore.store.domain.packaging;

import java.util.List;

public record Packaging(PackageType packageType, List<Protection> protections) {

    public Packaging {
        protections = List.copyOf(protections);
    }
}
