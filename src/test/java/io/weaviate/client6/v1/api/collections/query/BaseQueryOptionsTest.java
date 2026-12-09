package io.weaviate.client6.v1.api.collections.query;

import org.assertj.core.api.Assertions;
import org.junit.Test;

import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBase;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoSearchGet;

public class BaseQueryOptionsTest {
  @Test
  public void test_filters_varargs() {
    var gt1 = Filter.property("n").gt(1);
    var lt3 = Filter.property("n").lt(3);

    var got = filters(FetchObjects.of(q -> q.filters(gt1, lt3)));
    var want = filters(FetchObjects.of(q -> q.filters(Filter.and(gt1, lt3))));

    Assertions.assertThat(got).isEqualTo(want);
  }

  private static WeaviateProtoBase.Filters filters(FetchObjects query) {
    var req = WeaviateProtoSearchGet.SearchRequest.newBuilder();
    query.appendTo(req);
    return req.getFilters();
  }
}
