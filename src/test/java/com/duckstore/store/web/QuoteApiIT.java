package com.duckstore.store.web;

import com.duckstore.support.MySqlIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The store's quote endpoint end to end, priced from real warehouse rows. */
@AutoConfigureMockMvc
class QuoteApiIT extends MySqlIntegrationTest {

    @Autowired MockMvc mvc;

    @BeforeEach
    void stock() {
        jdbc.update("INSERT INTO ducks (color, size, price, quantity) VALUES "
                + "('Red','Large',10.00,400), ('Red','Large',12.50,900), ('Yellow','Small',3.20,2500)");
        jdbc.update("INSERT INTO ducks (color, size, price, quantity, deleted) VALUES ('Red','Large',1.00,999,TRUE)");
    }

    private ResultActions quote(String json) throws Exception {
        return mvc.perform(post("/api/store/quotes").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void quotesTheWorkedExample() throws Exception {
        quote("""
                {"color":"Red","size":"Large","quantity":150,"country":"USA","shippingMode":"Air"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.packageType").value("WOOD"))
                .andExpect(jsonPath("$.protection", contains("POLYSTYRENE_BALLS")))
                .andExpect(jsonPath("$.destination").value("US"))
                .andExpect(jsonPath("$.currency").value("USD"))
                .andExpect(jsonPath("$.lots", hasSize(1)))
                .andExpect(jsonPath("$.lots[0].unitPrice").value(10.00))
                .andExpect(jsonPath("$.breakdown[*].code", contains(
                        "SUBTOTAL", "VOLUME_DISCOUNT", "PACKAGE_WOOD", "DESTINATION_US", "SHIPPING_AIR")))
                .andExpect(jsonPath("$.breakdown[1].rate").value(-0.20))
                .andExpect(jsonPath("$.breakdown[3].amount").value(226.80))
                .andExpect(jsonPath("$.total").value(5986.80));
    }

    @Test
    void ordersBeyondCheapestLotUseTheNextPrice() throws Exception {
        quote("""
                {"color":"Red","size":"Large","quantity":500,"country":"us","shippingMode":"sea"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lots", hasSize(2)))
                .andExpect(jsonPath("$.protection", contains("MOISTURE_ABSORBING_BEADS", "BUBBLE_WRAP_BAGS")))
                .andExpect(jsonPath("$.total").value(5603.80));
    }

    @Test
    void plasticByAirGetsBubbleWrap() throws Exception {
        quote("""
                {"color":"Yellow","size":"Small","quantity":50,"country":"Germany","shippingMode":"Air"}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.packageType").value("PLASTIC"))
                .andExpect(jsonPath("$.protection", contains("BUBBLE_WRAP_BAGS")))
                .andExpect(jsonPath("$.total").value(1702.40));
    }

    @Test
    void notEnoughStockIs422WithAvailableQuantity() throws Exception {
        quote("""
                {"color":"Red","size":"Large","quantity":1301,"country":"US","shippingMode":"Land"}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.available").value(1300))
                .andExpect(jsonPath("$.requested").value(1301));
        quote("""
                {"color":"Black","size":"Large","quantity":1,"country":"US","shippingMode":"Land"}""")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.available").value(0));
    }

    @Test
    void invalidOrdersAre400() throws Exception {
        quote("""
                {"color":"Red","size":"Large","quantity":0,"country":"US","shippingMode":"Air"}""")
                .andExpect(status().isBadRequest());
        quote("""
                {"color":"Red","size":"Large","quantity":1,"country":"","shippingMode":"Air"}""")
                .andExpect(status().isBadRequest());
        quote("""
                {"color":"Red","size":"Large","quantity":1,"country":"US","shippingMode":"Rocket"}""")
                .andExpect(status().isBadRequest());
        quote("""
                {"color":"Red","size":"Large","quantity":1,"country":"US","shippingMode":"Air","price":1}""")
                .andExpect(status().isBadRequest());
        quote("""
                {"color":"Red","size":"Large","quantity":1,"country":"U5A","shippingMode":"Air"}""")
                .andExpect(status().isBadRequest());
    }
}
