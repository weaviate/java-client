package io.weaviate.client6.v1.internal.rest;

import java.io.IOException;
import java.util.Collections;
import java.util.concurrent.ExecutionException;

import javax.net.ssl.TrustManagerFactory;

import org.assertj.core.api.Assertions;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockserver.integration.ClientAndServer;
import org.mockserver.model.HttpRequest;
import org.mockserver.model.HttpResponse;

import io.weaviate.client6.v1.api.WeaviateApiException;
import io.weaviate.client6.v1.internal.Timeout;
import io.weaviate.testutil.truststore.SingleTrustManagerFactory;
import io.weaviate.testutil.truststore.SpyTrustManager;

public class DefaultRestTransportTest {
  private static final String HTML_ERROR = "<html><head><title>502 Bad Gateway</title></head>"
      + "<body><center><h1>502 Bad Gateway</h1></center></body></html>";

  private ClientAndServer mockServer;
  private DefaultRestTransport transport;
  private TrustManagerFactory tmf;

  @Before
  public void setUp() throws IOException {
    // MockServer does not verify exclusive ownership of the port
    // and using any well-known port like 8080 will produce flaky
    // test results with fairly confusing errors, like:
    //
    // path /mockserver/verifySequence was not found
    //
    // if another webserver is listening to that port.
    // We use 0 to let the underlying system find an available port.
    mockServer = ClientAndServer.startClientAndServer(0);
    mockServer.withSecure(true);

    tmf = SingleTrustManagerFactory.create(new SpyTrustManager());
    transport = new DefaultRestTransport(new RestTransportOptions(
        "https", "localhost", mockServer.getLocalPort(),
        Collections.emptyMap(), null, tmf, new Timeout()));
  }

  @Test
  public void testCustomTrustStore_sync() throws IOException {
    transport.performRequest(null, OptionalEndpoint.noBodyOptional(
        request -> "GET", request -> "/", request -> null, (code, response) -> null));

    mockServer.verify(
        HttpRequest.request()
            .withMethod("GET")
            .withPath("/v1/"));

    var spy = SpyTrustManager.getSpy(tmf);
    Assertions.assertThat(spy).get()
        .as("HttpClient uses custom TrustManager")
        .returns(true, SpyTrustManager::wasUsed);
  }

  @Test
  public void testCustomTrustStore_async() throws IOException, ExecutionException, InterruptedException {
    transport.performRequestAsync(null, OptionalEndpoint.noBodyOptional(
        request -> "GET", request -> "/", request -> null, (code, response) -> null)).get();

    mockServer.verify(
        HttpRequest.request()
            .withMethod("GET")
            .withPath("/v1/"));

    var spy = SpyTrustManager.getSpy(tmf);
    Assertions.assertThat(spy).get()
        .as("HttpClient uses custom TrustManager")
        .returns(true, SpyTrustManager::wasUsed);
  }

  @Test
  public void testNonJsonErrorBody_sync() {
    mockServer.when(HttpRequest.request().withMethod("GET").withPath("/v1/"))
        .respond(HttpResponse.response()
            .withStatusCode(502)
            .withHeader("Content-Type", "text/html")
            .withBody(HTML_ERROR));

    var thrown = Assertions.catchThrowable(() -> transport.performRequest(null, endpoint()));

    Assertions.assertThat(thrown)
        .as("non-JSON error body does not crash error deserialization")
        .isInstanceOf(WeaviateApiException.class);
    assertApiException((WeaviateApiException) thrown, 502, HTML_ERROR);
  }

  @Test
  public void testNonJsonErrorBody_async() {
    mockServer.when(HttpRequest.request().withMethod("GET").withPath("/v1/"))
        .respond(HttpResponse.response()
            .withStatusCode(503)
            .withHeader("Content-Type", "text/plain")
            .withBody("Service Unavailable"));

    var thrown = Assertions.catchThrowable(() -> transport.performRequestAsync(null, endpoint()).get());

    Assertions.assertThat(thrown)
        .as("non-JSON error body does not crash error deserialization")
        .isInstanceOf(ExecutionException.class)
        .hasCauseInstanceOf(WeaviateApiException.class);
    assertApiException((WeaviateApiException) thrown.getCause(), 503, "Service Unavailable");
  }

  @Test
  public void testJsonErrorBody() {
    mockServer.when(HttpRequest.request().withMethod("GET").withPath("/v1/"))
        .respond(HttpResponse.response()
            .withStatusCode(422)
            .withHeader("Content-Type", "application/json")
            .withBody("{\"error\": [{\"message\": \"invalid request\"}]}"));

    var thrown = Assertions.catchThrowable(() -> transport.performRequest(null, endpoint()));

    Assertions.assertThat(thrown).isInstanceOf(WeaviateApiException.class);
    assertApiException((WeaviateApiException) thrown, 422, "invalid request");
  }

  private OptionalEndpoint<Object, Object> endpoint() {
    return OptionalEndpoint.noBodyOptional(
        request -> "GET", request -> "/", request -> null, (code, response) -> null);
  }

  private void assertApiException(WeaviateApiException ex, int statusCode, String error) {
    // The exception carries the request URI as the HTTP client reports it:
    // path only, without scheme and host.
    var requestUri = "/v1/";

    Assertions.assertThat(ex.isHTTP()).isTrue();
    Assertions.assertThat(ex.httpStatusCode()).isEqualTo(statusCode);
    Assertions.assertThat(ex.endpoint()).isEqualTo(requestUri);
    Assertions.assertThat(ex.getError()).isEqualTo(error);
    Assertions.assertThat(ex).hasMessage("HTTP %d: GET %s: %s".formatted(statusCode, requestUri, error));
  }

  @After
  public void tearDown() throws Exception {
    mockServer.stop();
    transport.close();
  }
}
