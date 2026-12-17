package com.duckstore.store.application;

import com.duckstore.store.domain.order.LotAllocator;
import com.duckstore.store.domain.packaging.PackagingPolicy;
import com.duckstore.store.domain.pricing.PricingPipeline;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Wires the framework-free store domain into Spring. */
@Configuration
class StoreConfiguration {

    @Bean
    PackagingPolicy packagingPolicy() {
        return PackagingPolicy.standard();
    }

    @Bean
    PricingPipeline pricingPipeline() {
        return PricingPipeline.standard();
    }

    @Bean
    LotAllocator lotAllocator() {
        return new LotAllocator();
    }
}
