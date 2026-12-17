package com.duckstore.warehouse.web;

import com.duckstore.support.MySqlIntegrationTest;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
    void listIsSortedByQuantityAndHidesDeleted() throws Exception {
        addDuck("Red", "Large", "1", 30);
        addDuck("Green", "Large", "1", 10);
        int gone = idOf(addDuck("Black", "Large", "1", 20));
        mvc.perform(delete("/api/ducks/{id}", gone)).andExpect(status().isNoContent());

        mvc.perform(get("/api/ducks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].quantity").value(10))
                .andExpect(jsonPath("$[1].quantity").value(30));
        mvc.perform(get("/api/ducks?order=desc")).andExpect(jsonPath("$[0].quantity").value(30));
        mvc.perform(get("/api/ducks?order=sideways")).andExpect(status().isBadRequest());
    }

    @Test
    void editChangesPriceAndQuantityOnly() throws Exception {
        int id = idOf(addDuck("Green", "Medium", "8.75", 100));

        mvc.perform(patch("/api/ducks/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":9.5,\"quantity\":80,\"version\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(9.5))
                .andExpect(jsonPath("$.quantity").value(80))
                .andExpect(jsonPath("$.version").value(1));

        mvc.perform(patch("/api/ducks/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"color\":\"Red\",\"quantity\":1,\"version\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Malformed request"));
    }

    @Test
    void staleEditIsAConflict() throws Exception {
        int id = idOf(addDuck("Green", "Medium", "8.75", 100));
        addDuck("Green", "Medium", "8.75", 1);    // merge bumps the version to 1

        mvc.perform(patch("/api/ducks/{id}", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":50,\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("changed by someone else")));
    }

    @Test
    void editIntoAnExistingDuckIsAConflict() throws Exception {
        addDuck("Red", "Small", "5.00", 1);
        int other = idOf(addDuck("Red", "Small", "6.00", 1));

        mvc.perform(patch("/api/ducks/{id}", other).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"price\":5,\"version\":0}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("already has price 5")));
    }

    @Test
    void deletedDuckIsGoneButDeleteIsIdempotent() throws Exception {
        int id = idOf(addDuck("Black", "Small", "3", 4));

        mvc.perform(delete("/api/ducks/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(delete("/api/ducks/{id}", id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/ducks/{id}", id)).andExpect(status().isNotFound());
        mvc.perform(patch("/api/ducks/{id}", id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\":1,\"version\":1}")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/ducks/{id}", 999_999)).andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT deleted FROM ducks WHERE id = ?", Boolean.class, id)).isTrue();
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
        mvc.perform(patch("/api/ducks/1").contentType(MediaType.APPLICATION_JSON).content("{\"version\":0}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/ducks/abc")).andExpect(status().isBadRequest());
    }

    @Test
    void acceptsLabelsInAnyCase() throws Exception {
        addDuck("red", "xlarge", "1", 1).andExpect(status().isCreated())
                .andExpect(jsonPath("$.duck.color").value("Red"))
                .andExpect(jsonPath("$.duck.size").value("XLarge"));
    }

    @Test
    void concurrentAddRequestsKeepOneDuck() throws Exception {
        int requests = 40;
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> statuses = new ArrayList<>();
        for (int i = 0; i < requests; i++) {
            Callable<Integer> call = () -> {
                start.await();
                return addDuck("Yellow", "Small", "3.20", 5).andReturn().getResponse().getStatus();
            };
            statuses.add(pool.submit(call));
        }
        start.countDown();
        List<Integer> codes = new ArrayList<>();
        for (Future<Integer> s : statuses) {
            codes.add(s.get());
        }
        pool.shutdown();

        assertThat(codes).containsOnly(200, 201);
        assertThat(codes).filteredOn(c -> c == 201).hasSize(1);
        mvc.perform(get("/api/ducks"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].quantity").value(requests * 5));
    }
}
