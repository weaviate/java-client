package io.weaviate.client6.v1.api.collections.query;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoAggregate;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBaseSearch;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoSearchGet;

public class NearObjectTargetTest {
  private static final String UUID = "4e69fb44-6ad7-4e0e-98ad-40d3249620f0";

  @Test
  public void noTargetPreservesExistingSearchAndAggregateRequests() {
    var query = NearObject.of(UUID, q -> q.distance(.3f));
    var search = WeaviateProtoSearchGet.SearchRequest.newBuilder();
    var aggregate = WeaviateProtoAggregate.AggregateRequest.newBuilder();
    query.appendTo(search);
    query.appendTo(aggregate);

    assertThat(search.getNearObject().getId()).isEqualTo(UUID);
    assertThat(search.getNearObject().hasTargets()).isFalse();
    assertThat(aggregate.getNearObject()).isEqualTo(search.getNearObject());
    assertThat(search.getNearObject().getDistance()).isCloseTo(.3, org.assertj.core.data.Offset.offset(.00001));

    // Existing users can still call the original record constructor.
    var legacy = new NearObject(UUID, query.distance(), null, null, null, query.common());
    var legacySearch = WeaviateProtoSearchGet.SearchRequest.newBuilder();
    legacy.appendTo(legacySearch);
    assertThat(legacySearch.getNearObject()).isEqualTo(search.getNearObject());
  }

  @Test
  public void singleNamedTargetIsSentForSearchAndAggregate() {
    var query = NearObject.of(UUID).withTargetVector("title");
    var search = WeaviateProtoSearchGet.SearchRequest.newBuilder();
    var aggregate = WeaviateProtoAggregate.AggregateRequest.newBuilder();
    query.appendTo(search);
    query.appendTo(aggregate);

    assertThat(search.getNearObject().getTargets().getTargetVectorsList()).containsExactly("title");
    assertThat(aggregate.getNearObject()).isEqualTo(search.getNearObject());
  }

  @Test
  public void combinedWeightedTargetsUseExistingTargetSerialization() {
    var target = Target.manualWeights(UUID, Target.weight("title", .25f), Target.weight("image", .75f));
    var query = NearObject.of(UUID).withTarget(target);
    var search = WeaviateProtoSearchGet.SearchRequest.newBuilder();
    var aggregate = WeaviateProtoAggregate.AggregateRequest.newBuilder();
    query.appendTo(search);
    query.appendTo(aggregate);

    var targets = search.getNearObject().getTargets();
    assertThat(targets.getTargetVectorsList()).containsExactly("title", "image");
    assertThat(targets.getCombination()).isEqualTo(WeaviateProtoBaseSearch.CombinationMethod.COMBINATION_METHOD_TYPE_MANUAL);
    assertThat(targets.getWeightsForTargetsList()).hasSize(2);
    assertThat(targets.getWeightsForTargets(0).getTarget()).isEqualTo("title");
    assertThat(targets.getWeightsForTargets(0).getWeight()).isEqualTo(.25f);
    assertThat(targets.getWeightsForTargets(1).getTarget()).isEqualTo("image");
    assertThat(targets.getWeightsForTargets(1).getWeight()).isEqualTo(.75f);
    assertThat(aggregate.getNearObject()).isEqualTo(search.getNearObject());
  }

  @Test
  public void wrapperKeepsCommonOptionsAndAnUnnamedTargetUnset() {
    var base = NearObject.of(UUID, q -> q.limit(4).rerank(Rerank.by("name")));
    var query = base.withTarget(Target.uuid(UUID));
    var search = WeaviateProtoSearchGet.SearchRequest.newBuilder();
    query.appendTo(search);

    assertThat(query.common()).isSameAs(base.common());
    assertThat(query.rerank()).isSameAs(base.rerank());
    assertThat(search.getLimit()).isEqualTo(4);
    assertThat(search.getNearObject().hasTargets()).isFalse();
    assertThat(NearObject.class.getRecordComponents()).extracting(component -> component.getName())
        .containsExactly("uuid", "distance", "certainty", "rerank", "diversity", "common");
  }
}
