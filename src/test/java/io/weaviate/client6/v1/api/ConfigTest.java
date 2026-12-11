package io.weaviate.client6.v1.api;

import java.net.URI;
import java.util.List;

import org.assertj.core.api.Assertions;
import org.junit.Test;

public class ConfigTest {

  private static final String HEADER_KEY = "X-Weaviate-Client";

  @Test
  public void testHeaderPresence() {
    Config config = new Config.Local().build();
    Assertions.assertThat(config.headers()).containsKey(HEADER_KEY);
    Assertions.assertThat(config.headers().get(HEADER_KEY)).isNotEmpty();

    config = new Config.WeaviateCloud("http://localhost/", Authentication.apiKey("test_key")).build();
    Assertions.assertThat(config.headers()).containsKey(HEADER_KEY);
    Assertions.assertThat(config.headers().get(HEADER_KEY)).isNotEmpty();

    config = new Config.Custom().httpHost("localhost").build();
    Assertions.assertThat(config.headers()).containsKey(HEADER_KEY);
    Assertions.assertThat(config.headers().get(HEADER_KEY)).isNotEmpty();
  }

  @Test
  public void testWeaviateCloudHost() {
    var auth = Authentication.apiKey("test_key");
    for (String clusterUrl : List.of(
        "my-cluster.weaviate.cloud",
        "my-cluster.weaviate.cloud:443",
        "my-cluster.weaviate.cloud:443/about",
        "https://my-cluster.weaviate.cloud",
        "https://my-cluster.weaviate.cloud:443",
        "https://my-cluster.weaviate.cloud:443/about")) {
      Config config = new Config.WeaviateCloud(clusterUrl, auth).build();
      Assertions.assertThat(config.scheme()).as(clusterUrl).isEqualTo("https");
      Assertions.assertThat(config.httpHost()).as(clusterUrl).isEqualTo("my-cluster.weaviate.cloud");
      Assertions.assertThat(config.grpcHost()).as(clusterUrl).isEqualTo("grpc-my-cluster.weaviate.cloud");
      Assertions.assertThat(config.httpPort()).as(clusterUrl).isEqualTo(443);
      Assertions.assertThat(config.grpcPort()).as(clusterUrl).isEqualTo(443);
    }
  }

  @Test
  public void testWeaviateCloudHostWithPort() {
    var auth = Authentication.apiKey("test_key");

    // Hosts which URI does not parse as an authority.
    for (String clusterUrl : List.of("1-cluster.weaviate.cloud:443", "my_cluster.weaviate.cloud:443")) {
      Config config = new Config.WeaviateCloud(clusterUrl, auth).build();
      Assertions.assertThat(config.httpHost()).as(clusterUrl).isEqualTo(clusterUrl.split(":")[0]);
    }

    Config config = new Config.WeaviateCloud(URI.create("my-cluster.weaviate.cloud:443"), auth).build();
    Assertions.assertThat(config.httpHost()).isEqualTo("my-cluster.weaviate.cloud");
  }
}
