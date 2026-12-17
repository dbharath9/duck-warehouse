package com.duckstore.store.web;

import com.duckstore.store.application.Quote;
import com.duckstore.store.application.QuoteService;
import com.duckstore.store.domain.order.AllocatedLot;
import com.duckstore.store.domain.order.Destination;
import com.duckstore.store.domain.order.Order;
import com.duckstore.store.domain.order.ShippingMode;
import com.duckstore.store.domain.packaging.PackageType;
import com.duckstore.store.domain.packaging.Packaging;
import com.duckstore.store.domain.packaging.Protection;
import com.duckstore.store.domain.pricing.BreakdownLine;
import com.duckstore.store.domain.pricing.PriceBreakdown;
import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A fractional quantity in an order is a 400, never silently truncated. No database needed. */
@WebMvcTest(QuoteController.class)
class QuoteJsonNumbersWebTest {

    @Autowired MockMvc mvc;
    @MockitoBean QuoteService service;

    private ResultActions quote(String quantity) throws Exception {
        return mvc.perform(post("/api/store/quotes").contentType(MediaType.APPLICATION_JSON).content("""
                {"color":"Red","size":"Large","quantity":%s,"country":"USA","shippingMode":"Land"}"""
                .formatted(quantity)));
    }

    @Test
    void rejectsFractionalQuantity() throws Exception {
        quote("1.5")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));
        verifyNoInteractions(service);
    }

    @Test
    void acceptsWholeQuantity() throws Exception {
        Order order = new Order(Color.RED, Size.LARGE, 2, Destination.USA, ShippingMode.LAND);
        BigDecimal cost = new BigDecimal("20.00");
        given(service.quote(any())).willReturn(new Quote(order,
                new Packaging(PackageType.WOOD, List.of(Protection.POLYSTYRENE_BALLS)),
                List.of(new AllocatedLot(new BigDecimal("10.00"), 2)),
                new PriceBreakdown(List.of(BreakdownLine.flat("SUBTOTAL", "Ducks: 2 units", cost)), cost)));

        quote("2").andExpect(status().isOk());

        ArgumentCaptor<Order> sent = ArgumentCaptor.forClass(Order.class);
        verify(service).quote(sent.capture());
        assertThat(sent.getValue().quantity()).isEqualTo(2);
    }
}
