package com.conduit360.app.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * TEST SCAFFOLDING ONLY. These internal endpoints exist so tests can exercise the filter
 * chain (request id, QUERY re-dispatch) and the error envelope. They stay unauthenticated
 * only until platform security arrives in a later phase; they carry no business meaning
 * and must never grow any.
 *
 * <p>/internal/ping is mapped for GET and POST on the same path: GET proves request-id
 * behavior, POST is the re-dispatch target that lets an inbound HTTP QUERY round-trip
 * through {@link QueryMethodFilter}.</p>
 */
@RestController
public class PingController {

    @RequestMapping(path = "/internal/ping", method = {RequestMethod.GET, RequestMethod.POST})
    public Map<String, Object> ping() {
        return Map.of("pong", true);
    }

    /**
     * Minimal validated endpoint so tests can trigger MethodArgumentNotValidException and
     * assert the ProblemDetail shape. Test scaffolding, same caveats as ping.
     */
    @PostMapping("/internal/echo")
    public Map<String, Object> echo(@Valid @RequestBody EchoRequest request) {
        return Map.of("message", request.message());
    }

    public record EchoRequest(@NotBlank String message) {
    }
}
