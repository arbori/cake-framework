package cake.web.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.time.Instant;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class JsonBodyErrorTest {
    private JsonNode post(String path, String json) throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn(path);
        when(request.getReader()).thenReturn(new BufferedReader(new StringReader(json)));

        HttpServletResponse response = mock(HttpServletResponse.class);
        StringWriter output = new StringWriter();
        when(response.getWriter()).thenReturn(new PrintWriter(output));

        new RootServlet().service(request, response);

        verify(response).setStatus(400);
        verify(response).setContentType("application/json");
        verify(response).setCharacterEncoding("UTF-8");
        assertFalse(output.toString().contains("private-value"));

        JsonNode body = new ObjectMapper().readTree(output.toString());
        assertEquals("JSON_PARSE_ERROR", body.get("code").asString());
        assertEquals(path, body.get("path").asString());
        assertEquals("POST", body.get("method").asString());
        assertFalse(body.get("message").asString().isBlank());
        assertFalse(body.get("error").asString().isBlank());
        Instant.parse(body.get("timestamp").asString());
        return body;
    }

    @Test
    void malformedJsonReportsLocationWithoutEchoingInput() throws Exception {
        JsonNode error = post("/loan/capture/customer", "\n{\n  \"name\": private-value}");
        assertTrue(error.get("error").asString().contains("line 3"));
        assertTrue(error.get("error").asString().contains("column"));
    }

    @Test
    void trailingDocumentIsMalformed() throws Exception {
        post("/loan/capture/customer", "{} {}");
    }

    @Test
    void serverReadFailureIsNotAClientError() throws Exception {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn("POST");
        when(request.getRequestURI()).thenReturn("/loan/capture/customer");
        when(request.getReader()).thenThrow(new IOException("read failed"));
        HttpServletResponse response = mock(HttpServletResponse.class);
        when(response.getWriter()).thenReturn(new PrintWriter(new StringWriter()));

        new RootServlet().service(request, response);

        verify(response).setStatus(500);
    }

    @Test
    void reportsNestedField() throws Exception {
        JsonNode error = post("/loan/capture/customer",
                "{\"customerRequest\":{\"addressRequest\":{\"city\":[\"private-value\"]}}}");
        assertEquals("addressRequest.city", error.get("field").asString());
        assertTrue(error.get("error").asString().contains("string"));
    }

    @Test
    void reportsIndexAndFieldForListsAndArrays() throws Exception {
        JsonNode list = post("/loan/capture/customer", "[{}, {\"salary\":\"private-value\"}]");
        assertEquals("[1].salary", list.get("field").asString());
        assertTrue(list.get("error").asString().contains("number"));

        JsonNode array = post("/loan/capture/address", "[{\"city\":{\"unexpected\":\"private-value\"}}]");
        assertEquals("[0].city", array.get("field").asString());
    }

    @Test
    void missingWrapperIdentifiesExpectedKey() throws Exception {
        JsonNode error = post("/loan/capture/customer", "{\"other\":\"private-value\"}");
        assertEquals("customerRequest", error.get("field").asString());
    }
}
