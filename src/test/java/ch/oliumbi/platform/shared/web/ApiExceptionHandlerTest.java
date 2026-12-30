package ch.oliumbi.platform.shared.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.resource.NoResourceFoundException;

class ApiExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new FailingController())
            .setControllerAdvice(new ApiExceptionHandler())
            .addFilters(new RequestIdFilter())
            .build();

    @Test
    void unexpectedErrorsUseTheStructuredEnvelopeWithARequestId() throws Exception {
        mvc.perform(get("/boom").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(header().exists(RequestIdFilter.REQUEST_ID_HEADER))
                .andExpect(jsonPath("$.error.code").value("internal.unexpected"))
                .andExpect(jsonPath("$.error.message").value("Unexpected error"))
                .andExpect(jsonPath("$.error.requestId").isString())
                .andExpect(jsonPath("$.error.fields").isArray());
    }

    @Test
    void invalidJsonAndInvalidBodiesAreClientValidationErrors() throws Exception {
        mvc.perform(post("/validate-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("name"))
                .andExpect(jsonPath("$.error.fields[0].code").value("validation.invalid"));

        mvc.perform(post("/validate-body")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"));
    }

    @Test
    void missingParametersAndMalformedPathVariablesAreClientValidationErrors() throws Exception {
        mvc.perform(get("/require-parameter"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("site"));

        mvc.perform(get("/uuid/not-a-uuid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("id"));
    }

    @Test
    void unsupportedSortFieldsAndOversizedUploadsHaveDedicatedClientErrors() throws Exception {
        mvc.perform(get("/unsupported-sort"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("unknownField"));

        mvc.perform(multipart("/upload-too-large"))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.error.code").value("asset.upload_too_large"))
                .andExpect(jsonPath("$.error.message").value("Upload exceeds the size limit"));
    }

    @Test
    void missingMultipartPartsAreValidationErrors() throws Exception {
        mvc.perform(multipart("/require-part"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.fields[0].path").value("metadata"));
    }

    @Test
    void persistenceAndConcurrencyFailuresAreMappedToClientFacingStatuses() throws Exception {
        mvc.perform(get("/integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(get("/concurrency"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("resource.conflict"));
        mvc.perform(get("/transient"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("internal.unavailable"));
        mvc.perform(get("/storage-down"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("internal.unavailable"));
    }

    @Test
    void frameworkClientErrorsKeepTheirHttpStatusAndEnvelope() throws Exception {
        mvc.perform(get("/missing-resource"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("resource.not_found"))
                .andExpect(jsonPath("$.error.message").value("Resource not found"));

        mvc.perform(get("/only-post"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.message").value("Method not allowed"));

        mvc.perform(post("/json-only").contentType(MediaType.TEXT_PLAIN).content("plain"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.message").value("Unsupported media type"));

        mvc.perform(get("/json-response").accept(MediaType.TEXT_PLAIN))
                .andExpect(status().isNotAcceptable())
                .andExpect(jsonPath("$.error.code").value("validation.failed"))
                .andExpect(jsonPath("$.error.message").value("Not acceptable"));
    }

    @RestController
    static class FailingController {

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("boom");
        }

        @PostMapping("/validate-body")
        String validateBody(@Valid @RequestBody Payload payload) {
            return payload.name();
        }

        @GetMapping("/require-parameter")
        String requireParameter(@RequestParam String site) {
            return site;
        }

        @GetMapping("/uuid/{id}")
        String uuid(@PathVariable UUID id) {
            return id.toString();
        }

        @GetMapping("/unsupported-sort")
        String unsupportedSort() {
            throw new org.springframework.data.core.PropertyReferenceException(
                    "unknownField",
                    org.springframework.data.core.TypeInformation.of(Payload.class),
                    java.util.List.of());
        }

        @PostMapping("/upload-too-large")
        String uploadTooLarge() {
            throw new org.springframework.web.multipart.MaxUploadSizeExceededException(50L * 1024 * 1024);
        }

        @PostMapping(value = "/require-part", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
        String requirePart(@org.springframework.web.bind.annotation.RequestPart("metadata") String metadata) {
            return metadata;
        }

        @GetMapping("/integrity")
        String integrity() {
            throw new org.springframework.dao.DataIntegrityViolationException("duplicate");
        }

        @GetMapping("/concurrency")
        String concurrency() {
            throw new org.springframework.dao.CannotAcquireLockException("locked");
        }

        @GetMapping("/transient")
        String transientFailure() {
            throw new org.springframework.dao.TransientDataAccessException("transient") {};
        }

        @GetMapping("/storage-down")
        String storageDown() {
            throw new org.springframework.dao.DataAccessResourceFailureException("down");
        }

        @GetMapping("/missing-resource")
        String missingResource() throws NoResourceFoundException {
            throw new NoResourceFoundException(HttpMethod.GET, "/does-not-exist", "");
        }

        @PostMapping("/only-post")
        String onlyPost() {
            return "ok";
        }

        @PostMapping(value = "/json-only", consumes = MediaType.APPLICATION_JSON_VALUE)
        String jsonOnly(@RequestBody Payload payload) {
            return payload.name();
        }

        @GetMapping(value = "/json-response", produces = MediaType.APPLICATION_JSON_VALUE)
        Payload jsonResponse() {
            return new Payload("ok");
        }
    }

    record Payload(@NotBlank String name) {}
}
