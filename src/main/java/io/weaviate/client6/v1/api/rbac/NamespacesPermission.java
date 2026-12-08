package io.weaviate.client6.v1.api.rbac;

import java.util.Arrays;
import java.util.List;

import com.google.gson.annotations.SerializedName;

public record NamespacesPermission(
    @SerializedName("namespace") String namespace,
    @SerializedName("actions") List<Action> actions) implements Permission {

  public NamespacesPermission(String namespace, Action... actions) {
    this(namespace, Arrays.asList(actions));
  }

  @Override
  public Permission.Kind _kind() {
    return Permission.Kind.NODES;
  }

  @Override
  public Object self() {
    return this;
  }

  public enum Action implements RbacAction<Action> {
    @SerializedName("manage_namespaces")
    MANAGE("manage_namespaces");

    private final String jsonValue;

    private Action(String jsonValue) {
      this.jsonValue = jsonValue;
    }

    @Override
    public String jsonValue() {
      return jsonValue;
    }
  }
}
