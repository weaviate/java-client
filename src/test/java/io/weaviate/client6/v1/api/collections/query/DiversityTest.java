package io.weaviate.client6.v1.api.collections.query;

import org.assertj.core.api.Assertions;
import org.junit.Test;

import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBaseSearch.Selection.MMR;

public class DiversityTest {
  @Test
  public void test_mmr_toProto() {
    var mmr = Diversity.mmr(d -> d.limit(3).balance(.2f).minDistance(.1f)).toProto().getMmr();

    Assertions.assertThat(mmr)
        .returns(3, MMR::getLimit)
        .returns(.2f, MMR::getBalance)
        .returns(.1f, MMR::getMinDistance);
  }

  @Test
  public void test_mmr_toProto_onlyLimit() {
    var mmr = Diversity.mmr(d -> d.limit(3)).toProto().getMmr();

    Assertions.assertThat(mmr)
        .returns(3, MMR::getLimit)
        .returns(false, MMR::hasBalance)
        .returns(false, MMR::hasMinDistance);
  }
}
