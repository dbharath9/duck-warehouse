package com.duckstore.store.domain.order;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class DestinationTest {

    @ParameterizedTest
    @CsvSource({
            "USA, US", "us, US", "United States, US", "'  united   states of america ', US",
            "Bolivia, BO", "bo, BO", "BOL, BO",
            "India, IN", "in, IN", "IND, IN",
            "Germany, GERMANY", "de, DE"})
    void normalisesCountryNamesAndCodes(String input, String expectedCode) {
        assertThat(Destination.of(input).code()).isEqualTo(expectedCode);
    }
}
