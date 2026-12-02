package io.weaviate.containers;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;

import org.junit.rules.TestRule;
import org.junit.runner.Description;
import org.junit.runners.model.Statement;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.lifecycle.Startable;

import io.weaviate.client6.v1.api.Config;
import io.weaviate.client6.v1.api.WeaviateClient;
import io.weaviate.client6.v1.internal.ObjectBuilder;

public class Container {
  public static final Weaviate WEAVIATE = Weaviate.createDefault();
  public static final Model2Vec MODEL2VEC = Model2Vec.createDefault();
  public static final Img2VecNeural IMG2VEC_NEURAL = Img2VecNeural.createDefault();
  public static final MinIo MINIO = MinIo.createDefault();

  public static ContainerGroup compose(Weaviate weaviate, GenericContainer<?>... containers) {
    assert weaviate != WEAVIATE : "cannot compose with static WEAVIATE contaier";
    return new ContainerGroup(weaviate, containers);
  }

  public static TestRule asTestRule(Startable container) {
    return new PerTestSuite(container);
  };

  public static class ContainerGroup implements Startable {
    private final Network NETWORK = Network.newNetwork();
    private final Weaviate weaviate;
    private final List<GenericContainer<?>> containers;

    private ContainerGroup(Weaviate weaviate, GenericContainer<?>... containers) {
      this.weaviate = weaviate;
      this.containers = Arrays.asList(containers);

      weaviate.dependsOn(containers);
      setSharedNetwork();
    }

    public WeaviateClient getClient() {
      return weaviate.getClient();
    }

    public Weaviate getWeaviate() {
      return weaviate;
    }

    @Override
    public void start() {
      weaviate.start(); // testcontainers will resolve dependencies
    }

    @Override
    public void stop() {
      weaviate.stop();
      containers.stream()
          .dropWhile(c -> c == MODEL2VEC || c == IMG2VEC_NEURAL || c == MINIO)
          .forEach(GenericContainer::stop);
    }

    private void setSharedNetwork() {
      weaviate.setNetwork(NETWORK);
      containers.forEach(c -> c.setNetwork(NETWORK));
    }

    public TestRule asTestRule() {
      return new PerTestSuite(this);
    };
  }

  public static class PerTestSuite implements TestRule {
    private final Startable container;

    public PerTestSuite(Startable container) {
      this.container = container;
    }

    @Override
    public Statement apply(Statement base, Description description) {
      return new Statement() {
        @Override
        public void evaluate() throws Throwable {
          try {
            container.start();
            base.evaluate();
          } finally {
            container.stop();
          }
        }
      };
    }
  }
}
