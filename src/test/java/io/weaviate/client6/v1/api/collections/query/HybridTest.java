package io.weaviate.client6.v1.api.collections.query;

import org.assertj.core.api.Assertions;
import org.junit.Test;

import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBaseSearch.SearchOperatorOptions;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBaseSearch.SearchOperatorOptions.Operator;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBaseSearch.Selection.MMR;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoSearchGet;

public class HybridTest {
  @Test
  public void test_searchOperator() {
    var req = WeaviateProtoSearchGet.SearchRequest.newBuilder();

    Hybrid.of("red shoes", h -> h.searchOperator(SearchOperator.or(2))).appendTo(req);

    Assertions.assertThat(req.getHybridSearch().getBm25SearchOperator())
        .returns(Operator.OPERATOR_OR, SearchOperatorOptions::getOperator)
        .returns(2, SearchOperatorOptions::getMinimumOrTokensMatch);
  }

  @Test
  public void test_diversity() {
    var req = WeaviateProtoSearchGet.SearchRequest.newBuilder();

    Hybrid.of("red shoes", h -> h.diversity(Diversity.mmr(d -> d.limit(3).minDistance(.1f))))
        .appendTo(req);

    Assertions.assertThat(req.getHybridSearch().getSelection().getMmr())
        .returns(3, MMR::getLimit)
        .returns(.1f, MMR::getMinDistance);
  }
}
