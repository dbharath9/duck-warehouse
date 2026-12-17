package com.duckstore.warehouse.web;

import com.duckstore.support.MySqlIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Warehouse REST API end to end: HTTP → service → MyBatis → MySQL. */
@AutoConfigureMockMvc
class DuckApiIT extends MySqlIntegrationTest {

    @Autowired MockMvc mvc;

    private ResultActions addDuck(String color, String size, String price, int quantity) throws Exception {
        return mvc.perform(post("/api/ducks").contentType(MediaType.APPLICATION_JSON).content("""
                {"color":"%s","size":"%s","price":%s,"quantity":%d}""".formatted(color, size, price, quantity)));
    }

    private int idOf(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.duck.id");
    }

    @Test
    void addCreatesThenMerges() throws Exception {
        int id = idOf(addDuck("Red", "XLarge", "200", 10)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/ducks/")))
                .andExpect(jsonPath("$.merged").value(false))
                .andExpect(jsonPath("$.duck.color").value("Red"))
                .andExpect(jsonPath("$.duck.size").value("XLarge")));

        addDuck("Red", "XLarge", "200.00", 5)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.merged").value(true))
                .andExpect(jsonPath("$.duck.id").value(id))
                .andExpect(jsonPath("$.duck.quantity").value(15));
    }

    @Test
    void invalidInputIsRejectedWithProblemDetails() throws Exception {
        addDuck("Purple", "Large", "1", 1).andExpect(status().isBadRequest());
        addDuck("Red", "Huge", "1", 1).andExpect(status().isBadRequest());
        addDuck("Red", "Large", "0", 1)
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", containsString("application/problem+json")))
                .andExpect(jsonPath("$.errors[0].field").value("price"));
        addDuck("Red", "Large", "1.999", 1).andExpect(status().isBadRequest());
        addDuck("Red", "Large", "1", 0).andExpect(status().isBadRequest());
        addDuck("Red", "Large", "1", -5).andExpect(status().isBadRequest());
        mvc.perform(post("/api/ducks").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void acceptsLabelsInAnyCase() throws Exception {
        addDuck("red", "xlarge", "1", 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.duck.color").value("Red"))
                .andExpect(jsonPath("$.duck.size").value("XLarge"));
    }
}
