package io.weaviate.client6.v1.api.collections.batch;

import static java.util.Objects.requireNonNull;

import java.util.OptionalInt;
import java.util.function.Function;

import io.weaviate.client6.v1.api.collections.CollectionHandleDefaults;
import io.weaviate.client6.v1.internal.ObjectBuilder;
import io.weaviate.client6.v1.internal.TransportOptions;
import io.weaviate.client6.v1.internal.VersionSupport.SemanticVersion;
import io.weaviate.client6.v1.internal.grpc.GrpcTransport;
import io.weaviate.client6.v1.internal.orm.CollectionDescriptor;

public class WeaviateBatchClient<PropertiesT> {
  private final CollectionHandleDefaults defaults;
  private final CollectionDescriptor<PropertiesT> collectionDescriptor;
  private final GrpcTransport grpcTransport;

  public WeaviateBatchClient(
      GrpcTransport grpcTransport,
      CollectionDescriptor<PropertiesT> collectionDescriptor,
      CollectionHandleDefaults defaults) {
    this.defaults = requireNonNull(defaults, "defaults is null");
    this.collectionDescriptor = requireNonNull(collectionDescriptor, "collectionDescriptor is null");
    this.grpcTransport = requireNonNull(grpcTransport, "grpcTransport is null");
  }

  /** Copy constructor with new defaults. */
  public WeaviateBatchClient(WeaviateBatchClient<PropertiesT> c, CollectionHandleDefaults defaults) {
    this.defaults = requireNonNull(defaults, "defaults is null");
    this.collectionDescriptor = c.collectionDescriptor;
    this.grpcTransport = c.grpcTransport;
  }

  public BatchContext<PropertiesT> start(
      Function<BatchContext.Builder<PropertiesT>, ObjectBuilder<BatchContext<PropertiesT>>> fn) {
    int maxSizeBytes = requireServerSideBatching();

    StreamFactory<Message, Event> streamFactory = new TranslatingStreamFactory(grpcTransport::createStream);
    BatchContext.Builder<PropertiesT> builder = new BatchContext.Builder<>(
        streamFactory, maxSizeBytes, collectionDescriptor, defaults);
    BatchContext<PropertiesT> context = fn.apply(builder).build();

    if (isWeaviateCloudOnGoogleCloud(grpcTransport.host())) {
      context.scheduleReconnect(GCP_RECONNECT_INTERVAL_SECONDS);
    }

    context.start();
    return context;
  }

  public BatchContext<PropertiesT> start() {
    int maxSizeBytes = requireServerSideBatching();

    StreamFactory<Message, Event> streamFactory = new TranslatingStreamFactory(grpcTransport::createStream);
    BatchContext<PropertiesT> context = new BatchContext.Builder<>(
        streamFactory,
        maxSizeBytes,
        collectionDescriptor,
        defaults).build();

    if (isWeaviateCloudOnGoogleCloud(grpcTransport.host())) {
      context.scheduleReconnect(GCP_RECONNECT_INTERVAL_SECONDS);
    }

    context.start();
    return context;
  }

  /**
   * Check that the server supports server-side batching and return its
   * maximum gRPC message size.
   *
   * <p>
   * Older servers accept the batch stream, but never report results for the
   * objects, so closing the batch would block forever.
   */
  private int requireServerSideBatching() {
    grpcTransport.serverVersion().ifPresent(version -> {
      if (SemanticVersion.of(version).compareTo(SERVER_SIDE_BATCHING_VERSION) < 0) {
        throw new IllegalStateException(
            "Server-side batching requires Weaviate %s or later, but the server version is %s"
                .formatted(SERVER_SIDE_BATCHING_VERSION, version));
      }
    });

    OptionalInt maxSizeBytes = grpcTransport.maxMessageSizeBytes();
    if (maxSizeBytes.isEmpty()) {
      throw new IllegalStateException("Server must have grpcMaxMessageSize configured to use server-side batching");
    }
    return maxSizeBytes.getAsInt();
  }

  /** Earliest server version with server-side batching. */
  static final SemanticVersion SERVER_SIDE_BATCHING_VERSION = new SemanticVersion(1, 36);

  private static final int GCP_RECONNECT_INTERVAL_SECONDS = 160;

  private static boolean isWeaviateCloudOnGoogleCloud(String host) {
    return TransportOptions.isWeaviateDomain(host) && TransportOptions.isGoogleCloudDomain(host);
  }
}
