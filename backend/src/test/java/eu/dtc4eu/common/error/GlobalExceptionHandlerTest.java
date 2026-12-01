package eu.dtc4eu.common.error;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/facilities/1/scores");

    @Test
    void aMissingRequiredParameterIsTheClientsMistake() {
        ResponseEntity<ApiError> response =
                handler.handleUnexpected(new MissingServletRequestParameterException("questionnaireId", "Long"), request);
        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(response.getBody().message()).contains("questionnaireId");
        assertThat(response.getBody().path()).isEqualTo("/api/v1/facilities/1/scores");
    }

    @Test
    void anUnsupportedMethodKeepsItsOwnStatus() {
        ResponseEntity<ApiError> response =
                handler.handleUnexpected(new HttpRequestMethodNotSupportedException("DELETE"), request);
        assertThat(response.getStatusCode().value()).isEqualTo(405);
    }

    @Test
    void anythingElseIsStillAnUnexpectedError() {
        ResponseEntity<ApiError> response = handler.handleUnexpected(new IllegalStateException("boom"), request);
        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody().message()).isEqualTo("Unexpected error");
    }
}
