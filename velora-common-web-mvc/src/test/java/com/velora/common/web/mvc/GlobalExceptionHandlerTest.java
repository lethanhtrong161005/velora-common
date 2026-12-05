package com.velora.common.web.mvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.velora.common.core.exception.HttpException;
import com.velora.common.validation.DefaultViolationMapper;
import com.velora.common.web.response.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class GlobalExceptionHandlerTest {

    @Getter
    @Setter
    public static class Dto {
        @NotBlank(message = "Password is invalid.")
        private String password;
        @NotBlank(message = "Email is invalid.")
        private String email;
    }

    @RestController
    @RequiredArgsConstructor
    static class TestController {
        private final Validator validator;
        private final ResponseFactory factory = new ResponseFactory(new MdcTraceIdProvider());

        @GetMapping("/http")
        String http() { throw new HttpException(401, "Invalid username or password."); }

        @PostMapping("/body")
        String body(@Valid @RequestBody Dto dto) { return "ok"; }

        @GetMapping("/constraint")
        String constraint() { throw new ConstraintViolationException(validator.validate(new Dto())); }

        @GetMapping("/param")
        String param(@RequestParam int n) { return "ok"; }

        @GetMapping("/missing")
        String missing() throws Exception { throw new NoResourceFoundException(HttpMethod.GET, "x"); }

        @GetMapping("/boom")
        String boom() { throw new IllegalStateException("secret internal detail"); }

        @GetMapping("/ok")
        ResponseEntity<ApiResponse<String>> ok() { return factory.ok("Done.", "payload"); }

        @GetMapping("/ok-empty")
        ResponseEntity<ApiResponse<Void>> okEmpty() { return factory.ok("Done."); }

        @PostMapping("/created")
        ResponseEntity<ApiResponse<String>> created() {
            return factory.created(URI.create("/items/1"), "Created.", "item-1");
        }

        @PostMapping("/accepted")
        ResponseEntity<ApiResponse<String>> accepted() { return factory.accepted("Queued.", "job-1"); }

        @DeleteMapping("/no-content")
        ResponseEntity<Void> noContent() { return factory.noContent(); }

        @GetMapping("/page")
        ResponseEntity<ApiResponse<List<String>>> page() {
            return factory.page("Done.", List.of("a"), 1, 10, 1);
        }

        @GetMapping("/cursor")
        ResponseEntity<ApiResponse<List<String>>> cursor() {
            return factory.page("Done.", List.of("a"), 10, "next-1", null, true);
        }
    }

    private final ObjectMapper mapper = new ObjectMapper();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc = MockMvcBuilders.standaloneSetup(new TestController(validator))
                .setControllerAdvice(new GlobalExceptionHandler(new MdcTraceIdProvider(), new DefaultViolationMapper()))
                .setValidator(validator)
                .build();
    }

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    private JsonNode body(ResultActions actions) throws Exception {
        String raw = actions.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return mapper.readTree(raw);
    }

    @Test
    void httpException() throws Exception {
        JsonNode n = body(mvc.perform(get("/http")).andExpect(status().isUnauthorized()));
        assertThat(n.get("success").asBoolean()).isFalse();
        assertThat(n.has("message")).isFalse();
        assertThat(n.get("errors")).hasSize(1);
        assertThat(n.get("errors").get(0).get("message").asText()).isEqualTo("Invalid username or password.");
        assertThat(n.get("errors").get(0).has("field")).isFalse();
        assertThat(n.get("path").asText()).isEqualTo("/http");
    }

    @Test
    void batchValidationSorted() throws Exception {
        JsonNode n = body(mvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest()));
        assertThat(n.get("errors").get(0).get("field").asText()).isEqualTo("email");
        assertThat(n.get("errors").get(1).get("field").asText()).isEqualTo("password");
    }

    @Test
    void constraintViolation() throws Exception {
        JsonNode n = body(mvc.perform(get("/constraint")).andExpect(status().isBadRequest()));
        assertThat(n.get("errors").get(0).get("field").asText()).isEqualTo("email");
    }

    @Test
    void requestErrors() throws Exception {
        JsonNode badJson = body(mvc.perform(post("/body").contentType(MediaType.APPLICATION_JSON).content("{bad"))
                .andExpect(status().isBadRequest()));
        assertThat(badJson.get("errors").get(0).get("message").asText()).isEqualTo("Malformed request body.");

        JsonNode missingParam = body(mvc.perform(get("/param")).andExpect(status().isBadRequest()));
        assertThat(missingParam.get("errors").get(0).get("field").asText()).isEqualTo("n");
        assertThat(missingParam.get("errors").get(0).get("message").asText()).isEqualTo("Invalid request parameter.");

        JsonNode mismatch = body(mvc.perform(get("/param").param("n", "abc")).andExpect(status().isBadRequest()));
        assertThat(mismatch.get("errors").get(0).get("field").asText()).isEqualTo("n");
        assertThat(mismatch.get("errors").get(0).get("message").asText()).isEqualTo("Invalid request parameter.");

        JsonNode notFound = body(mvc.perform(get("/missing")).andExpect(status().isNotFound()));
        assertThat(notFound.get("errors").get(0).get("message").asText()).isEqualTo("Resource not found.");

        JsonNode wrongMethod = body(mvc.perform(post("/http")).andExpect(status().isMethodNotAllowed()));
        assertThat(wrongMethod.get("errors").get(0).get("message").asText()).isEqualTo("Method not allowed.");
    }

    @Test
    void unexpectedDoesNotLeak() throws Exception {
        ResultActions res = mvc.perform(get("/boom")).andExpect(status().isInternalServerError());
        String raw = res.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(raw).doesNotContain("secret internal detail");
        JsonNode n = mapper.readTree(raw);
        assertThat(n.get("errors").get(0).get("message").asText()).isEqualTo("Internal server error.");
    }

    @Test
    void traceIdFromMdcAndPathWithoutQuery() throws Exception {
        MDC.put("traceId", "abc123");
        JsonNode withTrace = body(mvc.perform(get("/http").param("q", "1")).andExpect(status().isUnauthorized()));
        assertThat(withTrace.get("traceId").asText()).isEqualTo("abc123");
        assertThat(withTrace.get("path").asText()).isEqualTo("/http");

        MDC.clear();
        JsonNode withoutTrace = body(mvc.perform(get("/http")).andExpect(status().isUnauthorized()));
        assertThat(withoutTrace.has("traceId")).isFalse();
    }

    @EnableWebMvc
    static class WebConfig {
    }

    @RestController
    static class SimpleController {
        @GetMapping("/http")
        String http() { throw new HttpException(401, "Unauthorized."); }
    }

    @RestControllerAdvice
    @Order(0)
    static class ServiceAdvice {
        @ExceptionHandler(HttpException.class)
        ResponseEntity<String> handle(HttpException ex) {
            return ResponseEntity.status(418).body("custom");
        }
    }

    @Test
    void serviceAdviceTakesPrecedence() throws Exception {
        assertThat(GlobalExceptionHandler.class.getAnnotation(Order.class).value())
                .isEqualTo(Ordered.LOWEST_PRECEDENCE);
        try (AnnotationConfigWebApplicationContext ctx = new AnnotationConfigWebApplicationContext()) {
            ctx.setServletContext(new org.springframework.mock.web.MockServletContext());
            ctx.register(WebConfig.class, SimpleController.class, VeloraWebMvcAutoConfiguration.class,
                    ServiceAdvice.class);
            ctx.refresh();
            MockMvc custom = MockMvcBuilders.webAppContextSetup(ctx).build();
            custom.perform(get("/http")).andExpect(status().isIAmATeapot());
        }
    }

    @Test
    void responseFactoryFillsPathAndTrace() throws Exception {
        MDC.put("traceId", "t1");
        JsonNode ok = body(mvc.perform(get("/ok")).andExpect(status().isOk()));
        assertThat(ok.get("success").asBoolean()).isTrue();
        assertThat(ok.get("message").asText()).isEqualTo("Done.");
        assertThat(ok.get("data").asText()).isEqualTo("payload");
        assertThat(ok.get("path").asText()).isEqualTo("/ok");
        assertThat(ok.get("traceId").asText()).isEqualTo("t1");

        JsonNode page = body(mvc.perform(get("/page")).andExpect(status().isOk()));
        assertThat(page.get("data").get(0).asText()).isEqualTo("a");
        assertThat(page.get("pagination").get("type").asText()).isEqualTo("OFFSET");
        assertThat(page.get("path").asText()).isEqualTo("/page");

        JsonNode cursor = body(mvc.perform(get("/cursor")).andExpect(status().isOk()));
        assertThat(cursor.get("pagination").get("type").asText()).isEqualTo("CURSOR");
        assertThat(cursor.get("pagination").get("nextCursor").asText()).isEqualTo("next-1");

        JsonNode okEmpty = body(mvc.perform(get("/ok-empty")).andExpect(status().isOk()));
        assertThat(okEmpty.has("data")).isFalse();

        ResultActions createdRes = mvc.perform(post("/created")).andExpect(status().isCreated());
        assertThat(createdRes.andReturn().getResponse().getHeader("Location")).isEqualTo("/items/1");
        JsonNode created = body(createdRes);
        assertThat(created.get("data").asText()).isEqualTo("item-1");
        assertThat(created.get("path").asText()).isEqualTo("/created");

        JsonNode accepted = body(mvc.perform(post("/accepted")).andExpect(status().isAccepted()));
        assertThat(accepted.get("data").asText()).isEqualTo("job-1");

        String emptyBody = mvc.perform(delete("/no-content"))
                .andExpect(status().isNoContent())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(emptyBody).isEmpty();

        ResponseFactory rf = new ResponseFactory(new MdcTraceIdProvider());
        assertThat(rf.status(HttpStatus.PARTIAL_CONTENT, "Partial.", "x").getStatusCode())
                .isEqualTo(HttpStatus.PARTIAL_CONTENT);
        assertThatThrownBy(() -> rf.status(HttpStatus.BAD_REQUEST, "Bad."))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
