package io.weaviate.integration;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.apache.hc.client5.http.classic.methods.HttpGet;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.net.URIBuilder;
import org.assertj.core.api.Assertions;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import io.weaviate.ConcurrentTest;
import io.weaviate.client6.v1.api.Authentication;
import io.weaviate.client6.v1.internal.TokenProvider;
import io.weaviate.client6.v1.internal.TokenProvider.Token;
import io.weaviate.client6.v1.internal.json.JSON;
import io.weaviate.client6.v1.internal.rest.RestTransport;
import io.weaviate.containers.Container;
import io.weaviate.containers.Container.ContainerGroup;
import io.weaviate.containers.MockOidc;
import io.weaviate.containers.Weaviate;

/**
 * Test that the client can use one of the supported authentication flows to
 * obtain a token from the OIDC provider and use it in a request to Weaviate.
 *
 * Running this test suite successfully requires talking to external services,
 * so tests will be skipped if we don't have internet. See
 * {@link #hasInternetConnection}.
 * Additionally, {@code OKTA_DUMMY_CI_PW} and {@code OKTA_CLIENT_SECRET}
 * environment variables must be set.
 */
public class OidcSupportITest extends ConcurrentTest {
  private static final String OKTA_DUMMY_CI_USERNAME = "test@test.de";
  private static final String OKTA_DUMMY_CI_PW = System.getenv("OKTA_DUMMY_CI_PW");

  /**
   * Weaviate container that uses WCS-backed OIDC provider.
   * Supports ResourceOwnerPassword and RefreshToken authentication flows.
   */
  private static final ContainerGroup wcsContainer = Container.compose(
      Weaviate.custom().withMockOidc().build(), MockOidc.issuer(), MockOidc.helper());

  private static final String OKTA_USERNAME_PASSWORD_CLIENT_ID = "0oa7iz2g41rNxv95B5d7";
  private static final String OKTA_CC_CLIENT_ID = "0oa7e9ipdkVZRUcxo5d7";
  private static final String OKTA_CLIENT_SECRET = System.getenv("OKTA_CLIENT_SECRET");

  /**
   * Weaviate container that uses Okta's dummy OIDC provider.
   * Supports ClientCredentials flow.
   */
  private static final Weaviate oktaCCContainer = Weaviate.custom()
      .withOidc(OKTA_CC_CLIENT_ID, "https://dev-32300990.okta.com/oauth2/aus7e9kxbwYQB0eht5d7", "cid",
          OKTA_CC_CLIENT_ID, List.of())
      .build();

  /**
   * Weaviate container that uses Okta's dummy OIDC provider.
   * Supports ResourceOwnerPassword flow.
   */
  private static final Weaviate oktaUsernamePasswordContainer = Weaviate.custom()
      .withOidc(OKTA_USERNAME_PASSWORD_CLIENT_ID, "https://dev-32300990.okta.com/oauth2/aus7iz3tna3kckRWS5d7", "sub",
          OKTA_DUMMY_CI_USERNAME, List.of("openid", "email"))
      .build();

  @BeforeClass
  public static void setUp() {
    MockOidc.ensureStarted();
  }

  /**
   * Exchange a Resource Owner Password grant for a bearer token
   * and authenticate with it.
   */
  @Test
  public void test_bearerToken() throws Exception {
    Token t = getMockOidcToken();
    var auth = Authentication.bearerToken(t.accessToken(), t.refreshToken(), 600);

    // Check that the new token authenticates requests.
    pingWeaviate(wcsContainer.getWeaviate(), auth);
    pingWeaviateAsync(wcsContainer.getWeaviate(), auth);
  }

  private Token getMockOidcToken() throws Exception {
    try (var client = HttpClients.createDefault()) {
      var request = new HttpGet(new URIBuilder()
          .setScheme("http")
          .setHost(MockOidc.helper().getHost())
          .setPort(MockOidc.helper().getMappedPort(MockOidc.HELPER_CONTAINER_PORT))
          .setPath("/tokens")
          .addParameter("subject", "admin-user")
          .build());

      return client.execute(request, response -> {
        if (response.getCode() / 100 != 2) {
          throw new IllegalStateException(
              "Failed to fetch tokens: " + response.getCode());
        }

        String json = EntityUtils.toString(response.getEntity());
        return JSON.deserialize(json, Token.class);
      });
    }
  }

  @Test
  public void test_resourceOwnerPassword() throws Exception {
    Assume.assumeTrue("OKTA_DUMMY_CI_PW is not set", OKTA_DUMMY_CI_PW != null &&
        !OKTA_DUMMY_CI_PW.isBlank());
    Assume.assumeTrue("no internet connection", hasInternetConnection());

    // Check normal resource owner password flow works.
    var password = Authentication.resourceOwnerPassword(
        OKTA_DUMMY_CI_USERNAME,
        OKTA_DUMMY_CI_PW,
        List.of("openid", "email"));
    var auth = SpyTokenProvider.spyOn(password);
    pingWeaviate(oktaUsernamePasswordContainer, auth);
    pingWeaviateAsync(oktaUsernamePasswordContainer, auth);

    // Get the token obtained by the wrapped TokenProvider.
    var t = auth.getToken();
    t = Token.expireAfter(t.accessToken(), t.refreshToken(), 1);

    // Wait for the token to expire. Because we're testing against a live IdP
    // and cannot control it at test, all other "mocking" options are more
    // intrusive. Verify the new token is different from the one before.
    waitForExpiry(t);
    pingWeaviate(oktaUsernamePasswordContainer, auth);

    var newT = auth.getToken();
    Assertions.assertThat(newT.accessToken())
        .as("expect access_token was refreshed")
        .isNotEqualTo(t.accessToken());
  }

  @Test
  public void test_clientCredentials() throws Exception {
    Assume.assumeTrue("OKTA_CLIENT_SECRET is not set", OKTA_CLIENT_SECRET != null && !OKTA_CLIENT_SECRET.isBlank());
    Assume.assumeTrue("no internet connection", hasInternetConnection());

    // Check norwal client credentials flow works.
    var cc = Authentication.clientCredentials(OKTA_CLIENT_SECRET, List.of());
    var auth = SpyTokenProvider.spyOn(cc);
    pingWeaviate(oktaCCContainer, auth);
    pingWeaviateAsync(oktaCCContainer, auth);

    // Get the token obtained by the wrapped TokenProvider.
    var t = auth.getToken();
    t = Token.expireAfter(t.accessToken(), t.refreshToken(), 1);

    // Wait for the token to expire. Because we're testing against a live IdP
    // and cannot control it at test, all other "mocking" options are more
    // intrusive. Verify the new token is different from the one before.
    waitForExpiry(t);
    pingWeaviate(oktaCCContainer, auth);

    var newT = auth.getToken();
    Assertions.assertThat(newT.accessToken())
        .as("expect access_token was refreshed")
        .isNotEqualTo(t.accessToken());
  }

  /** Send an HTTP and gRPC requests using a "sync" client. */
  private static void pingWeaviate(final Weaviate container, Authentication auth) throws Exception {
    try (final var client = container.getClient(conn -> conn.authentication(auth))) {
      // Make an authenticated HTTP call
      Assertions.assertThat(client.isLive()).isTrue();

      // Make an authenticated gRPC call
      var nsThings = unique("Things");
      client.collections.create(nsThings);
      var things = client.collections.use(nsThings);
      var randomUuid = UUID.randomUUID().toString();
      Assertions.assertThat(things.data.exists(randomUuid)).isFalse();
    }
  }

  /** Send an HTTP and gRPC requests using an "async" client. */
  private static void pingWeaviateAsync(final Weaviate container, Authentication auth) throws Exception {
    try (final var client = container.getClient(conn -> conn.authentication(auth))) {
      try (final var async = client.async()) {
        // Make an authenticated HTTP call
        Assertions.assertThat(async.isLive().join()).isTrue();

        // Make an authenticated gRPC call
        var nsThings = unique("Things");
        async.collections.create(nsThings).join();
        var things = async.collections.use(nsThings);
        var randomUuid = UUID.randomUUID().toString();
        Assertions.assertThat(things.data.exists(randomUuid).join()).isFalse();
      }
    }
  }

  private static boolean hasInternetConnection() {
    return ping("www.google.com");
  }

  private static boolean ping(String site) {
    InetSocketAddress addr = new InetSocketAddress(site, 80);
    try (final var sock = new Socket()) {
      sock.connect(addr, 3000);
      return true;
    } catch (IOException e) {
      return false;
    }
  }

  private static void waitForExpiry(Token t) {
    if (!t.isValid()) {
      return;
    }
    if (t.neverExpires()) {
      throw new IllegalStateException("token never expires");
    }
    try {
      Thread.sleep(Duration.ofSeconds(t.expiresIn()).toMillis());
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  /**
   * SpyTokenProvider is an Authentication implementation that spies on the
   * TokenProvider it creates and can expose tokens generated by it.
   */
  private static class SpyTokenProvider implements Authentication, TokenProvider {

    /** Spy on the TokenProvider returned by thie Authentication. */
    static SpyTokenProvider spyOn(Authentication auth) {
      return new SpyTokenProvider(auth);
    }

    /** Spy a token obtained by another TokenProvider. */
    static Token stealToken(Authentication auth) throws Exception {
      var spy = spyOn(auth);
      pingWeaviate(wcsContainer.getWeaviate(), spy);
      return spy.getToken();
    }

    private Authentication authentication;
    private TokenProvider tokenProvider;

    private SpyTokenProvider(Authentication actual) {
      this.authentication = actual;
    }

    @Override
    public TokenProvider getTokenProvider(RestTransport transport) {
      tokenProvider = authentication.getTokenProvider(transport);
      return this;
    }

    @Override
    public Token getToken() {
      return tokenProvider.getToken();
    }
  }
}
