package io.weaviate.client6.v1.api.collections.quantizers;

import java.util.function.Function;

import com.google.gson.annotations.SerializedName;

import io.weaviate.client6.v1.api.collections.Quantization;
import io.weaviate.client6.v1.internal.ObjectBuilder;

public record PQ(
    @SerializedName("enabled") boolean enabled,
    @SerializedName("centroids") Integer centroids,
    @SerializedName("segments") Integer segments,
    @SerializedName("encoder") Encoder encoder,
    @SerializedName("trainingLimit") Integer trainingLimit,
    @SerializedName("rescoreLimit") Integer rescoreLimit,
    @SerializedName("rescoreFactor") Float rescoreFactor,
    @SerializedName("bitCompression") Boolean bitCompression) implements Quantization {

  public enum EncoderType {
    @SerializedName("kmeans")
    KMEANS,
    @SerializedName("tile")
    TILE;
  }

  public enum EncoderDistribution {
    @SerializedName("normal")
    NORMAL,
    @SerializedName("log-normal")
    LOG_NORMAL;
  }

  public record Encoder(
      @SerializedName("type") EncoderType type,
      @SerializedName("distribution") EncoderDistribution distribution) {
  }

  @Override
  public Quantization.Kind _kind() {
    return Quantization.Kind.PQ;
  }

  @Override
  public Object _self() {
    return this;
  }

  public static PQ of() {
    return of(ObjectBuilder.identity());
  }

  public static PQ of(Function<Builder, ObjectBuilder<PQ>> fn) {
    return fn.apply(new Builder()).build();
  }

  public EncoderType encoderType() {
    if (this.encoder == null) {
      return null;
    }
    return this.encoder.type();
  }

  public EncoderDistribution encoderDistribution() {
    if (this.encoder == null) {
      return null;
    }
    return this.encoder.distribution();
  }

  public PQ(Builder builder) {
    this(
        builder.enabled,
        builder.centroids,
        builder.segments,
        builder.encoder,
        builder.trainingLimit,
        builder.rescoreLimit,
        builder.rescoreFactor,
        builder.bitCompression);
  }

  public static class Builder implements ObjectBuilder<PQ> {
    private boolean enabled = true;
    private Integer centroids;
    private Integer segments;
    private Encoder encoder;
    private Integer trainingLimit;
    private Integer rescoreLimit;
    private Float rescoreFactor;
    private Boolean bitCompression;

    public Builder enabled(boolean enabled) {
      this.enabled = enabled;
      return this;
    }

    public Builder centroids(int centroids) {
      this.centroids = centroids;
      return this;
    }

    public Builder segments(int segments) {
      this.segments = segments;
      return this;
    }

    public Builder encoderType(EncoderType encoderType) {
      if (this.encoder == null) {
        this.encoder = new Encoder(encoderType, null);
      } else {
        this.encoder = new Encoder(encoderType, this.encoder.distribution);
      }
      return this;
    }

    public Builder encoderDistribution(EncoderDistribution encoderDistribution) {
      if (this.encoder == null) {
        this.encoder = new Encoder(null, encoderDistribution);
      } else {
        this.encoder = new Encoder(this.encoder.type, encoderDistribution);
      }
      return this;
    }

    public Builder trainingLimit(int trainingLimit) {
      this.trainingLimit = trainingLimit;
      return this;
    }

    public Builder rescoreLimit(int rescoreLimit) {
      this.rescoreLimit = rescoreLimit;
      return this;
    }

    public Builder rescoreFactor(float rescoreFactor) {
      this.rescoreFactor = rescoreFactor;
      return this;
    }

    public Builder bitCompression(boolean enabled) {
      this.bitCompression = enabled;
      return this;
    }

    @Override
    public PQ build() {
      return new PQ(this);
    }
  }
}
