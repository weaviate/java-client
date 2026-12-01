package io.weaviate.client6.v1.api.rbac.users;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.Map;

import io.weaviate.client6.v1.internal.json.JSON;
import io.weaviate.client6.v1.internal.rest.Endpoint;
import io.weaviate.client6.v1.internal.rest.SimpleEndpoint;
import io.weaviate.client6.v1.internal.rest.UrlEncoder;

public record UpdateDbUserExpirationRequest(String userId, OffsetDateTime expiration) {

  public static final Endpoint<UpdateDbUserExpirationRequest, Void> _ENDPOINT = SimpleEndpoint.sideEffect(
      __ -> "PUT",
      request -> "/users/db/" + UrlEncoder.encodeValue(request.userId) + "/expiration",
      request -> Collections.emptyMap(),
      request -> {
        Map<String, Object> body = null;
        if (request.expiration == null) {
          body = Map.of("expiresAt", request.expiration());
        } else {
          body = Map.of("neverExpires", true);
        }
        return JSON.serialize(body);
      });
}
