package io.weaviate.client6.v1.api.collections.query;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.Test;

import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoSearchGet.MetadataResult;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoSearchGet.PropertiesResult;
import io.weaviate.client6.v1.internal.grpc.protocol.WeaviateProtoSearchGet.RefPropertiesResult;
import io.weaviate.client6.v1.internal.orm.CollectionDescriptor;

public class QueryResponseTest {
  @Test
  public void test_reference_metadata() {
    var publisher = PropertiesResult.newBuilder()
        .setTargetCollection("Publisher")
        .setMetadata(MetadataResult.newBuilder().setLastUpdateTimeUnixPresent(true).setLastUpdateTimeUnix(123L));
    var book = PropertiesResult.newBuilder()
        .setTargetCollection("Book")
        .setMetadata(MetadataResult.newBuilder().setCreationTimeUnixPresent(true).setCreationTimeUnix(0L))
        .addRefProps(RefPropertiesResult.newBuilder().setPropName("publisher").addProperties(publisher));
    var author = PropertiesResult.newBuilder()
        .addRefProps(RefPropertiesResult.newBuilder().setPropName("books").addProperties(book));

    var result = QueryResponse.unmarshalResultObject(author.build(), MetadataResult.getDefaultInstance(),
        CollectionDescriptor.ofMap("Author"));
    var bookRef = result.references().get("books").get(0).asWeaviateObject();
    var publisherRef = bookRef.references().get("publisher").get(0).asWeaviateObject();

    assertThat(bookRef.createdAt()).isEqualTo(0L);
    assertThat(bookRef.lastUpdatedAt()).isNull();
    assertThat(publisherRef.createdAt()).isNull();
    assertThat(publisherRef.lastUpdatedAt()).isEqualTo(123L);
  }
}
