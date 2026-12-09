package io.weaviate.client6.v1.api.collections.aggregate;

import org.assertj.core.api.Assertions;
import org.junit.Test;

import io.weaviate.client6.v1.api.collections.query.Filter;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoAggregate;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBase;

public class AggregationTest {
  @Test
  public void test_filters_varargs() {
    var gt1 = Filter.property("n").gt(1);
    var lt3 = Filter.property("n").lt(3);

    var got = filters(Aggregation.of(a -> a.filters(gt1, lt3)));
    var want = filters(Aggregation.of(a -> a.filters(Filter.and(gt1, lt3))));

    Assertions.assertThat(got).isEqualTo(want);
  }

  private static WeaviateProtoBase.Filters filters(Aggregation aggregation) {
    var req = WeaviateProtoAggregate.AggregateRequest.newBuilder();
    aggregation.appendTo(req);
    return req.getFilters();
  }
}
