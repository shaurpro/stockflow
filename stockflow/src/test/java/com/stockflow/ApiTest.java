package com.stockflow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Sends HTTP-style requests through the whole application, from JSON down to the database. */
@SpringBootTest
@AutoConfigureMockMvc
class ApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Test
    void placesReadsAndCancelsAnOrder() throws Exception {
        long product = newProduct();
        setStock(1, product, 5);
        setStock(2, product, 10);

        MockHttpServletResponse placed = placeOrder(newKey(), item(product, 12));
        assertThat(placed.getStatus()).isEqualTo(201);
        JsonNode order = body(placed);
        assertThat(placed.getHeader("Location")).isEqualTo("/orders/" + order.get("id").asLong());
        assertThat(order.get("status").asText()).isEqualTo("PLACED");
        assertThat(order.get("allocations").size()).isEqualTo(2);
        assertThat(totalStock(product)).isEqualTo(3);

        String url = "/orders/" + order.get("id").asLong();
        assertThat(body(send(get(url)))).isEqualTo(order);

        MockHttpServletResponse cancelled = send(post(url + "/cancel"));
        assertThat(cancelled.getStatus()).isEqualTo(200);
        assertThat(body(cancelled).get("status").asText()).isEqualTo("CANCELLED");
        assertThat(totalStock(product)).isEqualTo(15);

        assertThat(send(post(url + "/cancel")).getStatus()).isEqualTo(409);
        assertThat(totalStock(product)).isEqualTo(15);
    }

    @Test
    void oneUnavailableProductUndoesTheWholeOrder() throws Exception {
        long plenty = newProduct();
        long scarce = newProduct();
        setStock(1, plenty, 10);
        setStock(1, scarce, 1);
        String key = newKey();

        MockHttpServletResponse refused = placeOrder(key, item(plenty, 2) + "," + item(scarce, 5));
        assertThat(refused.getStatus()).isEqualTo(409);
        assertThat(body(refused).get("message").asText()).contains("only 1 available");
        assertThat(totalStock(plenty)).isEqualTo(10);

        // The failed attempt left nothing behind, so the same key works after a restock
        setStock(1, scarce, 5);
        assertThat(placeOrder(key, item(plenty, 2) + "," + item(scarce, 5)).getStatus()).isEqualTo(201);
    }

    @Test
    void repeatingARequestReturnsTheOriginalOrder() throws Exception {
        long product = newProduct();
        setStock(1, product, 10);
        String key = newKey();

        MockHttpServletResponse first = placeOrder(key, item(product, 2));
        MockHttpServletResponse second = placeOrder(key, item(product, 2));
        assertThat(first.getStatus()).isEqualTo(201);
        assertThat(second.getStatus()).isEqualTo(200);
        assertThat(body(second)).isEqualTo(body(first));
        assertThat(totalStock(product)).isEqualTo(8);

        assertThat(placeOrder(key, item(product, 9)).getStatus()).isEqualTo(409);
    }

    @Test
    void repeatedProductsInOneOrderAreCombined() throws Exception {
        long product = newProduct();
        setStock(1, product, 10);

        JsonNode order = body(placeOrder(newKey(), item(product, 2) + "," + item(product, 3)));

        assertThat(order.get("allocations").size()).isEqualTo(1);
        assertThat(order.get("allocations").get(0).get("quantity").asInt()).isEqualTo(5);
    }

    @Test
    void rejectsBadInputWith400() throws Exception {
        long product = newProduct();
        assertThat(placeOrder(newKey(), "").getStatus()).isEqualTo(400);
        assertThat(placeOrder(newKey(), "null").getStatus()).isEqualTo(400);
        assertThat(placeOrder(newKey(), item(product, 0)).getStatus()).isEqualTo(400);
        assertThat(placeOrder(newKey(), "{\"quantity\":1}").getStatus()).isEqualTo(400);
        assertThat(placeOrder("x".repeat(65), item(product, 1)).getStatus()).isEqualTo(400);
        assertThat(send(json(post("/orders"), "{not json")).getStatus()).isEqualTo(400);
        assertThat(send(json(post("/orders"), "{\"items\":[" + item(product, 1) + "]}")).getStatus())
                .as("missing Idempotency-Key").isEqualTo(400);
        assertThat(send(get("/orders/abc")).getStatus()).isEqualTo(400);
        assertThat(send(json(post("/products"), "{\"sku\":\" \",\"name\":\"Pen\"}")).getStatus()).isEqualTo(400);
        assertThat(putStock(1, product, -1).getStatus()).isEqualTo(400);
    }

    @Test
    void reportsMissingThingsWith404AndDuplicatesWith409() throws Exception {
        long product = newProduct();
        assertThat(send(get("/orders/999999")).getStatus()).isEqualTo(404);
        assertThat(send(post("/orders/999999/cancel")).getStatus()).isEqualTo(404);
        assertThat(send(get("/products/999999/stock")).getStatus()).isEqualTo(404);
        assertThat(placeOrder(newKey(), item(999999, 1)).getStatus()).isEqualTo(404);
        assertThat(putStock(999999, product, 1).getStatus()).isEqualTo(404);

        String body = "{\"sku\":\"" + newKey() + "\",\"name\":\"Pen\"}";
        assertThat(send(json(post("/products"), body)).getStatus()).isEqualTo(201);
        assertThat(send(json(post("/products"), body)).getStatus()).isEqualTo(409);
    }

    // ---- helpers ----

    private long newProduct() throws Exception {
        String body = "{\"sku\":\"" + newKey() + "\",\"name\":\"Test product\"}";
        return body(send(json(post("/products"), body))).get("id").asLong();
    }

    private void setStock(long warehouse, long product, int quantity) throws Exception {
        assertThat(putStock(warehouse, product, quantity).getStatus()).isEqualTo(200);
    }

    private MockHttpServletResponse putStock(long warehouse, long product, int quantity) throws Exception {
        return send(json(put("/warehouses/" + warehouse + "/stock"), item(product, quantity)));
    }

    private MockHttpServletResponse placeOrder(String key, String items) throws Exception {
        return send(json(post("/orders"), "{\"items\":[" + items + "]}").header("Idempotency-Key", key));
    }

    private long totalStock(long product) throws Exception {
        return body(send(get("/products/" + product + "/stock"))).get("totalAvailable").asLong();
    }

    private static String item(long product, int quantity) {
        return "{\"productId\":" + product + ",\"quantity\":" + quantity + "}";
    }

    private static String newKey() {
        return UUID.randomUUID().toString();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private MockHttpServletResponse send(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request).andReturn().getResponse();
    }

    private JsonNode body(MockHttpServletResponse response) throws Exception {
        return json.readTree(response.getContentAsString());
    }
}
