package io.weaviate.client6.v1.api;

import static java.util.Objects.requireNonNull;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import javax.net.ssl.TrustManagerFactory;

import io.grpc.netty.shaded.io.grpc.netty.NettyChannelBuilder;
import io.weaviate.client6.v1.internal.BuildInfo;
import io.weaviate.client6.v1.internal.ObjectBuilder;
import io.weaviate.client6.v1.internal.Proxy;
import io.weaviate.client6.v1.internal.Timeout;
import io.weaviate.client6.v1.internal.TokenProvider;
import io.weaviate.client6.v1.internal.TransportOptions;
import io.weaviate.client6.v1.internal.grpc.GrpcChannelOptions;
import io.weaviate.client6.v1.internal.rest.RestTransportOptions;

public record Config(
    String scheme,
    String httpHost,
    int httpPort,
    String grpcHost,
    int grpcPort,
    Map<String, String> headers,
    Authentication authentication,
    TrustManagerFactory trustManagerFactory,
    Timeout timeout,
    Proxy proxy,
    Function<NettyChannelBuilder, NettyChannelBuilder> channelBuilder) {

  public static Config of(Function<Custom, ObjectBuilder<Config>> fn) {
    return fn.apply(new Custom()).build();
  }

  private Config(Builder<?> builder) {
    this(
        builder.scheme,
        builder.httpHost,
        builder.httpPort,
        builder.grpcHost,
        builder.grpcPort,
        builder.headers,
        builder.authentication,
        builder.trustManagerFactory,
        builder.timeout,
        builder.proxy,
        builder.channelBuilder);
  }

  RestTransportOptions restTransportOptions() {
    return restTransportOptions(null);
  }

  RestTransportOptions restTransportOptions(TokenProvider tokenProvider) {
    return new RestTransportOptions(scheme, httpHost, httpPort, headers, tokenProvider, trustManagerFactory, timeout,
        proxy);
  }

  GrpcChannelOptions grpcTransportOptions() {
    return grpcTransportOptions(null);
  }

  GrpcChannelOptions grpcTransportOptions(TokenProvider tokenProvider) {
    return new GrpcChannelOptions(scheme, grpcHost, grpcPort, headers, tokenProvider, trustManagerFactory, timeout,
        proxy, channelBuilder);
  }

  private abstract static class Builder<SelfT extends Builder<SelfT>> implements ObjectBuilder<Config> {
    protected String scheme;

    protected String httpHost;
    protected int httpPort;
    protected String grpcHost;
    protected int grpcPort;
    protected Authentication authentication;
    protected TrustManagerFactory trustManagerFactory;
    protected Timeout timeout = new Timeout();
    protected Map<String, String> headers = new HashMap<>();
    protected Proxy proxy;
    protected Function<NettyChannelBuilder, NettyChannelBuilder> channelBuilder;

    /**
     * Set URL scheme. Subclasses may increase the visibility of this method to
     * {@code public} if using a different scheme is allowed.
     */
    @SuppressWarnings("unchecked")
    protected SelfT scheme(String scheme) {
      this.scheme = scheme;
      return (SelfT) this;
    }

    /**
     * Set port for REST requests. Subclasses may increase the visibility of this
     * method to {@code public} if using a different port is allowed.
     */
    @SuppressWarnings("unchecked")
    protected SelfT httpHost(String httpHost) {
      this.httpHost = trimScheme(httpHost);
      return (SelfT) this;
    }

    /**
     * Set port for gRPC requests. Subclasses may increase the visibility of this
     * method to {@code public} if using a different port is allowed.
     */
    @SuppressWarnings("unchecked")
    protected SelfT grpcHost(String grpcHost) {
      this.grpcHost = trimScheme(grpcHost);
      return (SelfT) this;
    }

    /** Remove leading http(s):// prefix from a URL, if present. */
    private String trimScheme(String url) {
      return url.replaceFirst("^https?\\/\\/", "");
    }

    /**
     * Provide a {@link TrustManagerFactory}. Subclasses which support
     * secure connection should expose this method.
     */
    @SuppressWarnings("unchecked")
    protected SelfT trustManagerFactory(TrustManagerFactory tmf) {
      this.trustManagerFactory = tmf;
      return (SelfT) this;
    }

    /**
     * Set authentication method. Setting this to {@code null} or omitting
     * will not use any authentication mechanism.
     */
    @SuppressWarnings("unchecked")
    public SelfT authentication(Authentication authz) {
      this.authentication = authz;
      return (SelfT) this;
    }

    /**
     * Set a single request header. The client does not support header lists,
     * so there is no equivalent {@code addHeader} to append to existing header.
     * This will be applied both to REST and gRPC requests.
     */
    @SuppressWarnings("unchecked")
    public SelfT setHeader(String key, String value) {
      this.headers.put(key, value);
      return (SelfT) this;
    }

    /**
     * Set multiple request headers.
     * This will be applied both to REST and gRPC requests.
     */
    @SuppressWarnings("unchecked")
    public SelfT setHeaders(Map<String, String> headers) {
      this.headers.putAll(Map.copyOf(headers));
      return (SelfT) this;
    }

    /**
     * Set connection, query, and insert timeout to the same value.
     *
     * @param timeoutSeconds Response timeout in seconds.
     */
    @SuppressWarnings("unchecked")
    public SelfT timeout(int timeoutSeconds) {
      this.timeout = new Timeout(timeoutSeconds);
      return (SelfT) this;
    }

    /**
     * Set individual connection, query, and insert timeouts.
     *
     * <p>
     * Because all inserts go over gRPC connection, the REST requests
     * will assume {@code querySeconds} timeouts.
     *
     * @param initSeconds   Connection timeout in seconds.
     * @param querySeconds  Response timeout for query requests.
     * @param insertSeconds Response timeout for insert requests.
     */
    @SuppressWarnings("unchecked")
    public SelfT timeout(int initSeconds, int querySeconds, int insertSeconds) {
      this.timeout = new Timeout(initSeconds, querySeconds, insertSeconds);
      return (SelfT) this;
    }

    /**
     * Set proxy for all requests.
     */
    @SuppressWarnings("unchecked")
    public SelfT proxy(Proxy proxy) {
      this.proxy = proxy;
      return (SelfT) this;
    }

    /**
     * Override or extend any of the configurations previously set for the gRPC
     * channel.
     *
     * <br>
     * This is best used to access the parameters specific to gRPC, which the client
     * does not expose directly, e.g. keepalive configuration. For other
     * configurations, like timeout and proxy, prefer using the APIs exposed by this
     * class.
     */
    @SuppressWarnings("unchecked")
    public SelfT grpcChannelOptions(Function<NettyChannelBuilder, NettyChannelBuilder> channelBuilder) {
      this.channelBuilder = requireNonNull(channelBuilder, "channelBuilder");
      return (SelfT) this;
    }

    /**
     * Weaviate will use the URL in this header to call Weaviate Embeddings
     * Service if an appropriate vectorizer is configured for collection.
     */
    private static final String HEADER_X_WEAVIATE_CLUSTER_URL = "X-Weaviate-Cluster-URL";
    private static final String HEADER_X_WEAVIATE_CLIENT = "X-Weaviate-Client";

    private static final String VERSION = "weaviate-client-java/"
        + ((!BuildInfo.TAGS.isBlank() && BuildInfo.TAGS != "unknown") ? BuildInfo.TAGS
            : (BuildInfo.BRANCH + "-" + BuildInfo.COMMIT_ID_ABBREV));

    @Override
    public Config build() {
      // For clusters hosted on Weaviate Cloud, Weaviate Embedding Service
      // will be available under the same domain.
      if (TransportOptions.isWeaviateDomain(httpHost) && authentication != null) {
        setHeader(HEADER_X_WEAVIATE_CLUSTER_URL, "https://" + httpHost + ":" + httpPort);
      }
      setHeader(HEADER_X_WEAVIATE_CLIENT, VERSION);
      return new Config(this);
    }
  }

  /**
   * Configuration for Weaviate instances deployed locally.
   *
   * <p>
   * Has sane defaults that match standard Weaviate deployment configuration:
   * <ul>
   * <li>{@code scheme: http}</li>
   * <li>{@code host: localhost}</li>
   * <li>{@code httpPort: 8080}</li>
   * <li>{@code grpcPort: 50051}</li>
   * </ul>
   */
  public static class Local extends Builder<Local> {
    public Local() {
      scheme("http");
      host("localhost");
      port(8080);
      grpcPort(50051);
    }

    /**
     * Set a different hostname.
     * This changes both {@code httpHost} and {@code grpcHost}.
     */
    public Local host(String host) {
      httpHost(host);
      grpcHost(host);
      return this;
    }

    /** Override default HTTP port. */
    public Local port(int port) {
      this.httpPort = port;
      return this;
    }

    /** Override default gRPC port. */
    public Local grpcPort(int port) {
      this.grpcPort = port;
      return this;
    }
  }

  /**
   * Configuration for instances hosted on Weaviate Cloud.
   * {@link WeaviateCloud} will create a secure client
   * with {@code schema: https} and {@code http-/grpcPort: 443}.
   *
   * Custom SSL certificates are suppored via
   * {@link #trustManagerFactory}.
   */
  public static class WeaviateCloud extends Builder<WeaviateCloud> {
    /**
     * @param httpHost Cluster address as a bare hostname ({@code example.com}),
     *                 a hostname with a port ({@code example.com:443}), or a
     *                 full URL ({@code https://example.com:443}).
     *                 The port, if present, is ignored: REST and gRPC
     *                 requests are always sent to port 443.
     */
    public WeaviateCloud(String httpHost, Authentication authentication) {
      scheme("https");
      super.httpHost(hostOf(httpHost));
      super.grpcHost("grpc-" + this.httpHost);
      this.httpPort = 443;
      this.grpcPort = 443;
      this.authentication = authentication;
    }

    public WeaviateCloud(URI clusterUri, Authentication authentication) {
      this(clusterUri.toString(), authentication);
    }

    /** Extract the hostname from {@code [scheme://]host[:port][/path]}. */
    private static String hostOf(String clusterUrl) {
      // URI reads a scheme-less "host:port" as an opaque URI, taking the host
      // for a scheme. Giving the address a "//" makes URI parse the host and
      // the port as an authority instead.
      URI uri = URI.create(clusterUrl.contains("://") || clusterUrl.startsWith("//") ? clusterUrl : "//" + clusterUrl);
      if (uri.getHost() != null) {
        return uri.getHost(); // [https:]//[example.com][:443]/about
      }

      // URI leaves an authority it does not recognise as a hostname (one with
      // an underscore, for one) unparsed, as "[userinfo@]host[:port]".
      String authority = uri.getAuthority();
      if (authority == null) {
        return "";
      }
      int hostStart = authority.lastIndexOf('@') + 1;
      int portStart = authority.lastIndexOf(':');
      return authority.substring(hostStart, portStart >= hostStart ? portStart : authority.length());
    }

    /**
     * Configure a custom TrustStore to validate third-party SSL certificates.
     *
     * <p>
     * Usage:
     *
     * <pre>{@code
     * // Create a TrustManagerFactory to validate custom certificates.
     * TrustManagerFactory tmf;
     * try (var keys = new FileInputStream("/path/to/custom/truststore.p12")) {
     *   KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
     *   trustStore.load(myKeys, "secret-password".toCharArra());
     *
     *   tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
     *   tmf.init(trustStore);
     * }
     *
     * // Pass it to wcd -> wcd.trustManagerFactory(tmf)
     * }</pre>
     */
    public WeaviateCloud trustManagerFactory(TrustManagerFactory tmf) {
      return super.trustManagerFactory(tmf);
    }
  }

  /** Configuration for custom Weaviate deployements. */
  public static class Custom extends Builder<Custom> {
    /**
     * Scheme controls which protocol will be used for the database connection.
     * REST and gRPC ports will be automatically inferred from it:
     * <strong>443</strong> for HTTPS connection and <strong>80</strong> for HTTP.
     *
     * These can be overriden with {@link #httpPort(int)} and
     * {@link #grpcPort(int)}.
     */
    public Custom scheme(String scheme) {
      httpPort("https".equals(scheme) ? 443 : 80);
      grpcPort("https".equals(scheme) ? 443 : 80);
      return super.scheme(scheme);
    }

    /** Set HTTP hostname. */
    public Custom httpHost(String httpHost) {
      super.httpHost(httpHost);
      return this;
    }

    /** Set HTTP port. */
    public Custom httpPort(int port) {
      this.httpPort = port;
      return this;
    }

    /** Set gRPC hostname. */
    public Custom grpcHost(String grpcHost) {
      super.grpcHost(grpcHost);
      return this;
    }

    /** Set gRPC port. */
    public Custom grpcPort(int port) {
      this.grpcPort = port;
      return this;
    }

    /**
     * Configure a custom TrustStore to validate third-party SSL certificates.
     *
     * <p>
     * Usage:
     *
     * <pre>{@code
     * // Create a TrustManagerFactory to validate custom certificates.
     * TrustManagerFactory tmf;
     * try (var keys = new FileInputStream("/path/to/custom/truststore.p12")) {
     *   KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
     *   trustStore.load(myKeys, "secret-password".toCharArra());
     *
     *   tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
     *   tmf.init(trustStore);
     * }
     *
     * // Pass it to custom -> custom.trustManagerFactory(tmf)
     * }</pre>
     */
    public Custom trustManagerFactory(TrustManagerFactory tmf) {
      return super.trustManagerFactory(tmf);
    }
  }
}
