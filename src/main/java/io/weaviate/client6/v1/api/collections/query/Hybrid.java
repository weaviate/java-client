package io.weaviate.client6.v1.api.collections.query;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import io.weaviate.client6.v1.api.collections.aggregate.AggregateObjectFilter;
import io.weaviate.client6.v1.api.collections.query.Target.CombinedTextTarget;
import io.weaviate.client6.v1.api.collections.query.Target.TextTarget;
import io.weaviate.client6.v1.internal.ObjectBuilder;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoAggregate;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBaseSearch;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoSearchGet;

public record Hybrid(
    Target searchTarget,
    List<String> queryProperties,
    SearchOperator searchOperator,
    Float alpha,
    QueryOperator near,
    FusionType fusionType,
    Float maxVectorDistance,
    Diversity diversity,
    BaseQueryOptions common)
    implements QueryOperator, AggregateObjectFilter {

  public static enum FusionType {
    RELATIVE_SCORE, RANKED;
  }

  public static final Hybrid of(String query) {
    return of(Target.text(List.of(query)));
  }

  public static final Hybrid of(String query, Function<Builder, ObjectBuilder<Hybrid>> fn) {
    return of(Target.text(List.of(query)), fn);
  }

  public static final Hybrid of(Target searchTarget) {
    return of(searchTarget, ObjectBuilder.identity());
  }

  public static final Hybrid of(Target searchTarget, Function<Builder, ObjectBuilder<Hybrid>> fn) {
    return fn.apply(new Builder(searchTarget)).build();
  }

  public Hybrid(Builder builder) {
    this(
        builder.searchTarget,
        builder.queryProperties,
        builder.searchOperator,
        builder.alpha,
        builder.near,
        builder.fusionType,
        builder.maxVectorDistance,
        builder.diversity,
        builder.baseOptions());
  }

  public static class Builder extends BaseQueryOptions.Builder<Builder, Hybrid> {
    // Required query parameters.
    private final Target searchTarget;

    // Optional query parameters.
    List<String> queryProperties = new ArrayList<>();
    SearchOperator searchOperator;
    Float alpha;
    QueryOperator near;
    FusionType fusionType;
    Float maxVectorDistance;
    Diversity diversity;

    public Builder(Target searchTarget) {
      this.searchTarget = searchTarget;
    }

    /** Select properties to be included in the results scoring. */
    public Builder queryProperties(String... properties) {
      return queryProperties(Arrays.asList(properties));
    }

    /** Select properties to be included in the results scoring. */
    public Builder queryProperties(List<String> properties) {
      this.queryProperties = properties;
      return this;
    }

    /**
     * Select <a href=
     * "https://docs.weaviate.io/weaviate/api/graphql/search-operators#bm25">BM25
     * Search Operator</a> to use.
     */
    public Builder searchOperator(SearchOperator searchOperator) {
      this.searchOperator = searchOperator;
      return this;
    }

    /**
     * Apply custom weighting between vector search and keyword search components.
     *
     * <ul>
     * <li>{@code alpha=1}: Pure BM25 search
     * <li>{@code alpha=0}: Pure vector search
     * <li>{@code alpha>0.5}: More weight to vector search
     * <li>{@code alpha<0.5}: More weight to BM25 search
     * </ul>
     */
    public Builder alpha(float alpha) {
      this.alpha = alpha;
      return this;
    }

    /**
     * Select the fusion algorithm for combining
     * vector search and keyword search results.
     */
    public Builder fusionType(FusionType fusionType) {
      this.fusionType = fusionType;
      return this;
    }

    /** Set the maximum allowable distance for the vector search component. */
    public Builder maxVectorDistance(float maxVectorDistance) {
      this.maxVectorDistance = maxVectorDistance;
      return this;
    }

    /**
     * Vector search component.
     *
     * @see NearVector#of
     */
    public Builder nearVector(NearVector nearVector) {
      this.near = nearVector;
      return this;
    }

    /**
     * Vector search component.
     *
     * @see NearText#of
     */
    public Builder nearText(NearText nearText) {
      this.near = nearText;
      return this;
    }

    /**
     * Apply diversity selection to the query results.
     */
    public Builder diversity(Diversity diversity) {
      this.diversity = diversity;
      return this;
    }

    @Override
    public final Hybrid build() {
      return new Hybrid(this);
    }
  }

  @Override
  public void appendTo(WeaviateProtoAggregate.AggregateRequest.Builder req) {
    if (common.limit() != null) {
      req.setLimit(common.limit());
    }
    req.setHybrid(protoBuilder());
  }

  @Override
  public final void appendTo(WeaviateProtoSearchGet.SearchRequest.Builder req) {
    common.appendTo(req);
    req.setHybridSearch(protoBuilder());
  }

  private WeaviateProtoBaseSearch.Hybrid.Builder protoBuilder() {
    var hybrid = WeaviateProtoBaseSearch.Hybrid.newBuilder()
        .addAllProperties(queryProperties);

    if (searchTarget instanceof TextTarget text) {
      hybrid.setQuery(text.query().get(0));
    } else if (searchTarget instanceof CombinedTextTarget combined) {
      hybrid.setQuery(combined.query().get(0));
    }

    if (searchOperator != null) {
      hybrid.setBm25SearchOperator(searchOperator.toProto());
    }

    if (alpha != null) {
      hybrid.setAlpha(alpha);
      hybrid.setAlphaParam(alpha);
      hybrid.setUseAlphaParam(true);
    }

    if (fusionType != null) {
      switch (fusionType) {
        case RANKED:
          hybrid.setFusionType(WeaviateProtoBaseSearch.Hybrid.FusionType.FUSION_TYPE_RANKED);
          break;
        case RELATIVE_SCORE:
          hybrid.setFusionType(WeaviateProtoBaseSearch.Hybrid.FusionType.FUSION_TYPE_RELATIVE_SCORE);
          break;
      }
    }

    if (maxVectorDistance != null) {
      hybrid.setVectorDistance(maxVectorDistance);
    }

    if (near != null) {
      if (near instanceof NearVector nv) {
        hybrid.setNearVector(nv.protoBuilder(false));
      } else if (near instanceof NearText nt) {
        hybrid.setNearText(nt.protoBuilder(false));
      }
    }

    var targets = WeaviateProtoBaseSearch.Targets.newBuilder();
    if (searchTarget.appendTargets(targets)) {
      hybrid.setTargets(targets);
    }

    if (diversity != null) {
      hybrid.setSelection(diversity.toProto());
    }

    return hybrid;
  }
}
