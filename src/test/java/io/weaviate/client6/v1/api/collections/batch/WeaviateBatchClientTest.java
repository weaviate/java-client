package io.weaviate.client6.v1.api.collections.batch;

import java.util.Map;
import java.util.Optional;

import org.assertj.core.api.Assertions;
import org.junit.Test;

import io.weaviate.client6.v1.api.collections.CollectionHandleDefaults;
import io.weaviate.client6.v1.internal.ObjectBuilder;
import io.weaviate.client6.v1.internal.orm.CollectionDescriptor;
import io.weaviate.testutil.transport.MockGrpcTransport;

public class WeaviateBatchClientTest {
  private static final CollectionDescriptor<Map<String, Object>> DESCRIPTOR = CollectionDescriptor.ofMap("Things");
  private static final CollectionHandleDefaults NONE_DEFAULTS = CollectionHandleDefaults.of(ObjectBuilder.identity());

  private static WeaviateBatchClient<Map<String, Object>> batchClient(String serverVersion) {
    var transport = new MockGrpcTransport() {
      @Override
      public Optional<String> serverVersion() {
        return Optional.of(serverVersion);
      }
    };
    return new WeaviateBatchClient<>(transport, DESCRIPTOR, NONE_DEFAULTS);
  }

  @Test
  public void test_start_serverTooOld() {
    var batch = batchClient("1.35.6");

    Assertions.assertThatThrownBy(batch::start)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("1.36")
        .hasMessageContaining("1.35.6");
  }

  @Test
  public void test_startWithOptions_serverTooOld() {
    var batch = batchClient("1.35.6");

    Assertions.assertThatThrownBy(() -> batch.start(ObjectBuilder.identity()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("1.36")
        .hasMessageContaining("1.35.6");
  }

  @Test
  public void test_start_serverSupportsBatching() {
    var batch = batchClient("1.36.0");

    // Past the version check, start() opens the stream,
    // which MockGrpcTransport does not implement.
    Assertions.assertThatThrownBy(batch::start)
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
