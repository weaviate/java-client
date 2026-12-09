package io.weaviate.client6.v1.api.rbac.users;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.function.Function;

import io.weaviate.client6.v1.internal.ObjectBuilder;
import io.weaviate.client6.v1.internal.json.JSON;
import io.weaviate.client6.v1.internal.rest.Endpoint;
import io.weaviate.client6.v1.internal.rest.SimpleEndpoint;
import io.weaviate.client6.v1.internal.rest.UrlEncoder;

public record CreateDbUserRequest(String userId, OffsetDateTime expiration) {

  public static final Endpoint<CreateDbUserRequest, String> _ENDPOINT = new SimpleEndpoint<>(
      __ -> "POST",
      request -> "/users/db/" + UrlEncoder.encodeValue(request.userId),
      request -> Collections.emptyMap(),
      request -> {
        if (request.expiration() == null) {
          return null;
        }
        return JSON.serialize(Map.of("expiresAt", request.expiration()));
      },
      (statusCode, response) -> JSON.deserialize(response, CreateDbUserResponse.class).apiKey());

  public static CreateDbUserRequest of(String userId, Function<Builder, ObjectBuilder<CreateDbUserRequest>> fn) {
    return fn.apply(new Builder(userId)).build();
  }

  public CreateDbUserRequest(Builder builder) {
    this(builder.userId, builder.expiration);
  }

  public static final class Builder implements ObjectBuilder<CreateDbUserRequest> {
    private final String userId;
    private OffsetDateTime expiration;

    public Builder(String userId) {
      this.userId = userId;
    }

    /* Set user expiration time. */
    public Builder expiration(OffsetDateTime expiration) {
      this.expiration = expiration;
      return this;
    }

    @Override
    public CreateDbUserRequest build() {
      return new CreateDbUserRequest(this);
    }
  }
}
