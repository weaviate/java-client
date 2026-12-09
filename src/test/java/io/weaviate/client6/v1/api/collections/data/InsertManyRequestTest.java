package io.weaviate.client6.v1.api.collections.data;

import java.util.Map;

import org.assertj.core.api.Assertions;
import org.junit.Test;

import io.weaviate.client6.v1.api.collections.CollectionHandleDefaults;
import io.weaviate.client6.v1.api.collections.WeaviateObject;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoBatch.BatchObject.SingleTargetRefProps;
import io.weaviate.client6.v1.internal.orm.CollectionDescriptor;

public class InsertManyRequestTest {
  @Test
  public void test_buildObject_groupsSingleTargetReferences() {
    var object = WeaviateObject.<Map<String, Object>>of(o -> o
        .reference("hasAwards", ObjectReference.uuids("uuid-1", "uuid-2"))
        .reference("hasAuthor", ObjectReference.uuid("uuid-3")));

    var got = InsertManyRequest.buildObject(object,
        CollectionDescriptor.ofMap("Things"), CollectionHandleDefaults.of(d -> d));

    Assertions.assertThat(got.getProperties().getSingleTargetRefPropsList())
        .containsExactlyInAnyOrder(
            SingleTargetRefProps.newBuilder()
                .setPropName("hasAwards").addUuids("uuid-1").addUuids("uuid-2").build(),
            SingleTargetRefProps.newBuilder()
                .setPropName("hasAuthor").addUuids("uuid-3").build());
  }
}
