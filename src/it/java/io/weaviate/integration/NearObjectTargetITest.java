package io.weaviate.integration;

import java.io.IOException;
import java.util.Map;

import org.assertj.core.api.Assertions;
import org.junit.Test;

import io.weaviate.ConcurrentTest;
import io.weaviate.client6.v1.api.WeaviateClient;
import io.weaviate.client6.v1.api.collections.Property;
import io.weaviate.client6.v1.api.collections.VectorConfig;
import io.weaviate.client6.v1.api.collections.Vectors;
import io.weaviate.client6.v1.api.collections.WeaviateObject;
import io.weaviate.client6.v1.api.collections.generate.GenerativeTask;
import io.weaviate.client6.v1.api.collections.generative.DummyGenerative;
import io.weaviate.client6.v1.api.collections.query.GroupBy;
import io.weaviate.client6.v1.api.collections.query.NearObject;
import io.weaviate.client6.v1.api.collections.query.Target;
import io.weaviate.containers.Container;

public class NearObjectTargetITest extends ConcurrentTest {
  private static final WeaviateClient client = Container.WEAVIATE.getClient();

  @Test
  public void namedVectorsSelectDifferentNeighboursAndCanBeCombined() throws IOException {
    var things = client.collections.create(ns("NamedVectors"), c -> c
        .properties(Property.text("name"))
        .generativeModule(new DummyGenerative())
        .vectorConfig(VectorConfig.selfProvided("title"), VectorConfig.selfProvided("image")));

    var anchor = things.data.insert(Map.of("name", "anchor"), o -> o.vectors(
        Vectors.of("title", new float[] { 1, 0 }), Vectors.of("image", new float[] { 0, 1 })));
    var titleMatch = things.data.insert(Map.of("name", "title match"), o -> o.vectors(
        Vectors.of("title", new float[] { 1, .1f }), Vectors.of("image", new float[] { 1, 0 })));
    var imageMatch = things.data.insert(Map.of("name", "image match"), o -> o.vectors(
        Vectors.of("title", new float[] { 0, 1 }), Vectors.of("image", new float[] { .1f, 1 })));

    var query = NearObject.of(anchor.uuid(), q -> q.excludeSelf().limit(1));
    var byTitle = things.query.nearObject(query.withTargetVector("title"));
    var byImage = things.query.nearObject(query.withTarget(Target.uuid("image", anchor.uuid())));
    Assertions.assertThat(byTitle.objects()).extracting(WeaviateObject::uuid).containsExactly(titleMatch.uuid());
    Assertions.assertThat(byImage.objects()).extracting(WeaviateObject::uuid).containsExactly(imageMatch.uuid());

    var both = Target.average(anchor.uuid(), "title", "image");
    var combined = things.query.nearObject(NearObject.of(anchor.uuid(), q -> q.limit(3)).withTarget(both));
    Assertions.assertThat(combined.objects()).extracting(WeaviateObject::uuid)
        .containsExactlyInAnyOrder(anchor.uuid(), titleMatch.uuid(), imageMatch.uuid());

    var aggregate = things.aggregate.nearObject(NearObject.of(anchor.uuid()).withTargetVector("title"),
        a -> a.includeTotalCount(true).objectLimit(3));
    Assertions.assertThat(aggregate.totalCount()).isEqualTo(3L);

    var grouped = things.query.nearObject(query.withTargetVector("title"), GroupBy.property("name", 3, 1));
    Assertions.assertThat(grouped.groups()).hasSize(1);
    var groupedAggregate = things.aggregate.nearObject(NearObject.of(anchor.uuid()).withTargetVector("title"),
        a -> a.includeTotalCount(true).objectLimit(3),
        io.weaviate.client6.v1.api.collections.aggregate.GroupBy.property("name"));
    Assertions.assertThat(groupedAggregate.groups()).hasSize(3);

    var generated = things.generate.nearObject(NearObject.of(anchor.uuid(), q -> q.limit(1))
        .withTargetVector("title"), GenerativeTask.of(g -> g.singlePrompt("describe {name}")));
    Assertions.assertThat(generated.objects()).hasSize(1);
    var groupedGenerated = things.generate.nearObject(NearObject.of(anchor.uuid(), q -> q.limit(1))
        .withTargetVector("title"), GenerativeTask.of(g -> g.singlePrompt("describe {name}")),
        GroupBy.property("name", 3, 1));
    Assertions.assertThat(groupedGenerated.groups()).hasSize(1);
  }

  @Test
  public void existingSingleVectorQueryNeedsNoTarget() throws IOException {
    var things = client.collections.create(ns("DefaultVector"), c -> c
        .properties(Property.text("name"))
        .vectorConfig(VectorConfig.selfProvided()));
    var inserted = things.data.insert(Map.of("name", "single"), o -> o.vectors(Vectors.of(new float[] { 1, 0 })));

    var result = things.query.nearObject(inserted.uuid());
    Assertions.assertThat(result.objects()).extracting(WeaviateObject::uuid).containsExactly(inserted.uuid());
  }
}
