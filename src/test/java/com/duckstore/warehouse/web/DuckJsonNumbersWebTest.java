package com.duckstore.warehouse.web;

import com.duckstore.warehouse.api.Color;
import com.duckstore.warehouse.api.Size;
import com.duckstore.warehouse.application.AddDuckResult;
import com.duckstore.warehouse.application.DuckService;
import com.duckstore.warehouse.domain.Duck;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Whole numbers stay whole: a fractional quantity is a 400, never silently truncated. No database needed. */
@WebMvcTest(DuckController.class)
class DuckJsonNumbersWebTest {

    @Autowired MockMvc mvc;
    @MockitoBean DuckService service;

    private static final Duck DUCK = new Duck(1, Color.RED, Size.LARGE, new BigDecimal("10.00"), 2, false, 0,
            LocalDateTime.now(), LocalDateTime.now());

    private ResultActions send(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                               String json) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void addRejectsFractionalQuantity() throws Exception {
        send(post("/api/ducks"), """
                {"color":"Red","size":"Large","price":10.00,"quantity":1.5}""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));
        verifyNoInteractions(service);
    }

    @Test
    void addAcceptsWholeQuantityAndIntegerPrice() throws Exception {
        given(service.add(any(), any(), any(), anyInt())).willReturn(new AddDuckResult(DUCK, false));
        send(post("/api/ducks"), """
                {"color":"Red","size":"Large","price":10,"quantity":2}""")
                .andExpect(status().isCreated());
        verify(service).add(Color.RED, Size.LARGE, new BigDecimal("10"), 2);
    }

    @Test
    void editRejectsFractionalQuantity() throws Exception {
        send(patch("/api/ducks/1"), """
                {"quantity":1.5,"version":0}""")
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void editAcceptsWholeQuantityAndIntegerPrice() throws Exception {
        given(service.update(eq(1), any(), any(), anyInt())).willReturn(DUCK);
        send(patch("/api/ducks/1"), """
                {"price":10,"quantity":2,"version":0}""")
                .andExpect(status().isOk());
        verify(service).update(1, new BigDecimal("10"), 2, 0);
    }
}
