package io.weaviate.client6.v1.api.collections.query;

import java.util.List;

import org.assertj.core.api.Assertions;
import org.junit.Test;

import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBase;

public class FilterTest {
  @Test
  public void test_containsAny_singleString() {
    assertSendsOneElementArray(
        Filter.property("tags").containsAny("tag1"),
        Filter.property("tags").containsAny(List.of("tag1")));
  }

  @Test
  public void test_containsAll_singleString() {
    assertSendsOneElementArray(
        Filter.property("tags").containsAll("tag1"),
        Filter.property("tags").containsAll(List.of("tag1")));
  }

  @Test
  public void test_containsNone_singleString() {
    assertSendsOneElementArray(
        Filter.property("tags").containsNone("tag1"),
        Filter.property("tags").containsNone(List.of("tag1")));
  }

  /** The server only accepts an array for the contains operators. */
  private static void assertSendsOneElementArray(Filter single, Filter list) {
    var got = proto(single);
    Assertions.assertThat(got.hasValueText()).as("sends a scalar value_text").isFalse();
    Assertions.assertThat(got.getValueTextArray().getValuesList()).containsExactly("tag1");
    Assertions.assertThat(got).isEqualTo(proto(list));
  }

  private static WeaviateProtoBase.Filters proto(Filter filter) {
    var builder = WeaviateProtoBase.Filters.newBuilder();
    filter.appendTo(builder);
    return builder.build();
  }
}
