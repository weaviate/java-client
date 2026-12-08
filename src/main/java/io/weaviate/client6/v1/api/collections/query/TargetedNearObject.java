package io.weaviate.client6.v1.api.collections.query;

import java.util.Objects;

import io.weaviate.client6.v1.api.collections.aggregate.AggregateObjectFilter;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoAggregate;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBaseSearch;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoSearchGet;

/** A near-object query with explicit target-vector selection. */
public record TargetedNearObject(NearObject query, Target target) implements QueryOperator, AggregateObjectFilter {
  public TargetedNearObject {
    Objects.requireNonNull(query, "query");
    Objects.requireNonNull(target, "target");
  }

  @Override
  public BaseQueryOptions common() {
    return query.common();
  }

  @Override
  public Rerank rerank() {
    return query.rerank();
  }

  @Override
  public void appendTo(WeaviateProtoSearchGet.SearchRequest.Builder req) {
    query.appendTo(req);
    appendTargets(req.getNearObjectBuilder());
  }

  @Override
  public void appendTo(WeaviateProtoAggregate.AggregateRequest.Builder req) {
    query.appendTo(req);
    appendTargets(req.getNearObjectBuilder());
  }

  private void appendTargets(WeaviateProtoBaseSearch.NearObject.Builder nearObject) {
    var targets = WeaviateProtoBaseSearch.Targets.newBuilder();
    if (target.appendTargets(targets)) {
      nearObject.setTargets(targets);
    }
  }
}
