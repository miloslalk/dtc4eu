package eu.dtc4eu.website.common.error;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("PATCH", "/api/public/contact");

    @Test
    void springWebExceptionsKeepTheirClientErrorStatus() {
        ResponseEntity<ApiError> method =
                handler.handleUnexpected(new HttpRequestMethodNotSupportedException("PATCH"), request);
        assertThat(method.getStatusCode().value()).isEqualTo(405);
        ResponseEntity<ApiError> media =
                handler.handleUnexpected(new HttpMediaTypeNotSupportedException("text/plain"), request);
        assertThat(media.getStatusCode().value()).isEqualTo(415);
    }

    @Test
    void anythingElseIsStillAnUnexpectedError() {
        ResponseEntity<ApiError> response = handler.handleUnexpected(new IllegalStateException("boom"), request);
        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody().message()).isEqualTo("Unexpected error");
    }
}
