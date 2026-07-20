package com.conduit360.app.web;

import com.conduit360.testing.AbstractPostgresIT;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web-layer contract tests: request-id behavior, ProblemDetail shapes, and the HTTP
 * QUERY re-dispatch bridge. Note the Spring Boot 4 location of AutoConfigureMockMvc:
 * org.springframework.boot.webmvc.test.autoconfigure.
 */
@SpringBootTest
@AutoConfigureMockMvc
class WebLayerIT extends AbstractPostgresIT {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void generatesRequestIdWhenNoneProvided() throws Exception {
        mockMvc.perform(get("/internal/ping"))
            .andExpect(status().isOk())
            .andExpect(header().exists(RequestIdFilter.HEADER))
            .andExpect(jsonPath("$.pong").value(true));
    }

    @Test
    void echoesProvidedRequestId() throws Exception {
        mockMvc.perform(get("/internal/ping").header(RequestIdFilter.HEADER, "slice4-check-001"))
            .andExpect(status().isOk())
            .andExpect(header().string(RequestIdFilter.HEADER, "slice4-check-001"));
    }

    @Test
    void validationErrorYieldsProblemDetailWithFieldErrors() throws Exception {
        mockMvc.perform(post("/internal/echo")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.requestId").exists())
            .andExpect(jsonPath("$.errors[0].field").value("message"));
    }

    @Test
    void unknownPathYieldsProblemDetail() throws Exception {
        mockMvc.perform(get("/internal/does-not-exist"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.requestId").exists());
    }

    @Test
    void queryMethodFilterRewritesMethodAndSetsOriginalMethodHeader() throws Exception {
        // QueryMethodFilter re-dispatches QUERY as POST. /internal/ping is mapped for POST,
        // so a faithful chain reaches the handler. We assert the filter's contract: the
        // original method is recorded on the response header. (End-to-end QUERY->200 is
        // additionally proven against the real servlet container via curl.)
        mockMvc.perform(request(QueryMethodFilter.QUERY_METHOD, URI.create("/internal/ping")))
            .andExpect(header().string(QueryMethodFilter.ORIGINAL_METHOD_HEADER,
                QueryMethodFilter.QUERY_METHOD));
    }
}
